package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.user.IConfirmEmailUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * The page that the links to confirm an e-mail open. Nothing happens until a click, because some mail servers open the
 * links to check them.
 */
@Path("/confirm-email")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class EmailConfirmationPageController {

    private static final String TITLE = "Confirm your e-mail";
    private static final Link ANOTHER_LINK = new Link("Ask for another link", "/confirm-email");

    private final IConfirmEmailUseCase confirmEmail;
    private final CurrentClient client;
    private final Pages pages;

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record ConfirmEmail(String token) implements TemplateInstance {
    }

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record AskForConfirmation() implements TemplateInstance {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open(@RestQuery String token) {
        return pages.show(200, TITLE, token == null ? new AskForConfirmation() : new ConfirmEmail(token));
    }

    @POST
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response confirm(@RestForm @NotNull @Size(max = 128) String token) {
        Result<Void> result = confirmEmail.complete(token);
        return result.isSuccess()
                ? pages.notice(200, "E-mail confirmed", "Thank you. This address is yours.",
                        new Link("Log in", "/login"))
                : pages.notice(result.getStatus(), "This link does not work", result.getError(), ANOTHER_LINK);
    }

    @POST
    @Path("/link")
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response askForLink(@RestForm @NotBlank @Email @Size(max = 320) String email) {
        Result<Void> result = confirmEmail.request(email, client.info());
        return result.isSuccess()
                ? pages.notice(200, "Look at your mailbox",
                        "If this e-mail waits for a confirmation, a link is on its way.", null)
                : Responses.problem(result);
    }
}
