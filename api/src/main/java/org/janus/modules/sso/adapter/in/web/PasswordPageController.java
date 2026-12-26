package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.Nullable;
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
import org.janus.modules.identity.port.in.credential.IRecoverPasswordUseCase;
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

/**
 * The pages for who forgot the password, and for who has to choose the first one.
 */
@Path("/")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class PasswordPageController {

    private static final String FORGOT = "/forgot-password";

    private final IRecoverPasswordUseCase recoverPassword;
    private final PasswordProperties properties;
    private final CurrentClient client;
    private final Pages pages;

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record ForgotPassword() implements TemplateInstance {
    }

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record ResetPassword(String token, int minLength, @Nullable String problem) implements TemplateInstance {
    }

    @GET
    @Path(FORGOT)
    @RunOnVirtualThread
    @PermitAll
    public Response forgot() {
        return pages.show(200, "Forgot your password?", new ForgotPassword());
    }

    @POST
    @Path(FORGOT)
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response askForLink(@RestForm @NotBlank @Email @Size(max = 320) String email) {
        Result<Void> result = recoverPassword.request(email, client.info());
        return result.isSuccess()
                ? pages.notice(200, "Look at your mailbox",
                        "If there is an account with this e-mail, a link is on its way.", null)
                : Responses.problem(result);
    }

    @GET
    @Path("/reset-password")
    @RunOnVirtualThread
    @PermitAll
    public Response open(@RestQuery String token) {
        return token == null ? pages.redirect(FORGOT) : choose(200, token, null);
    }

    @POST
    @Path("/reset-password")
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response reset(
            @RestForm @NotNull @Size(max = 128) String token,
            @RestForm @NotNull @Size(max = 128) String password
    ) {
        Result<Void> result = recoverPassword.complete(token, password);
        if (result.isSuccess()) {
            return pages.notice(200, "Password changed", "You can log in with it now.", new Link("Log in", "/login"));
        }
        if (result.getFieldErrors().isEmpty()) {
            return pages.notice(result.getStatus(), "This link does not work", result.getError(),
                    new Link("Ask for another link", FORGOT));
        }
        return choose(result.getStatus(), token, Refusals.explain(result));
    }

    private Response choose(int status, String token, @Nullable String problem) {
        return pages.show(status, "Choose a new password", new ResetPassword(token, properties.minLength(), problem));
    }
}
