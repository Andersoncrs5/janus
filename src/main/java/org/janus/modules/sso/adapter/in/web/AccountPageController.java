package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.social.port.in.login.IFindProvidersUseCase;
import org.janus.shared.infrastructure.web.page.Pages;

/**
 * Where people go who have nowhere else to go after the login.
 */
@Path("/account")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class AccountPageController {

    private final IFindProvidersUseCase findProviders;
    private final CurrentBrowser browser;
    private final Pages pages;

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Account(String name, String email, boolean hasProviders) implements TemplateInstance {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open() {
        return browser.session()
                .map(OpenedSession::user)
                .map(user -> pages.show(200, "Your account",
                        new Account(user.getFullName(), user.getEmail(), !findProviders.all().isEmpty())))
                .orElseGet(() -> pages.redirect(Destination.ACCOUNT.after("/login")));
    }
}
