package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.Nullable;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.sso.port.in.session.INameDestinationUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.properties.PasswordProperties;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

import java.util.List;

/**
 * Where people create their own accounts, if this installation lets them.
 */
@Path("/register")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class RegisterPageController {

    private final IRegisterUseCase register;
    private final INameDestinationUseCase nameDestination;
    private final PasswordProperties passwords;
    private final ProviderLinks providers;
    private final CurrentBrowser browser;
    private final CurrentClient client;
    private final Pages pages;

    /**
     * @param next        where the user goes after this
     * @param application who that is, if it is not Janus
     * @param login       where people go who already have an account
     * @param others      where people go on with the accounts that they have at other systems
     * @param minLength   of the password
     */
    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Register(
            String next,
            @Nullable String application,
            String login,
            List<Link> others,
            @Nullable String fullName,
            @Nullable String email,
            int minLength,
            @Nullable String problem
    ) implements TemplateInstance {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open(@RestQuery("continue") String next) {
        return register.isOpen()
                ? ask(200, Destination.of(next), null, null, null)
                : Responses.problem(403, "Registration is closed");
    }

    @POST
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response create(
            @RestForm("continue") String next,
            @RestForm @NotBlank @Size(max = 150) String fullName,
            @RestForm @NotBlank @Email @Size(max = 320) String email,
            @RestForm @NotBlank @Size(max = 128) String password
    ) {
        Destination destination = Destination.of(next);
        Result<LoginOutcome> result =
                register.execute(new CreateUserDTO(email, null, fullName, password), client.info());
        if (result.isFailure()) {
            return ask(result.getStatus(), destination, fullName, email, Refusals.explain(result));
        }
        return result.getData() instanceof LoginOutcome.Authenticated(OpenedSession opened)
                ? Response.fromResponse(pages.goOn("You are logged in", destination.path()))
                        .cookie(browser.keep(opened, false)).build()
                : pages.notice(200, "Look at your mailbox",
                        "We sent you a link to confirm that this address is yours. You can log in after that.",
                        new Link("Log in", destination.after("/login")));
    }

    private Response ask(int status, Destination destination,
                         @Nullable String fullName, @Nullable String email, @Nullable String problem) {
        return pages.show(status, "Create an account", new Register(
                destination.path(),
                nameDestination.execute(destination.path()).orElse(null),
                destination.after("/login"),
                providers.to(new Visit(destination.path(), false)),
                fullName,
                email,
                passwords.minLength(),
                problem));
    }
}
