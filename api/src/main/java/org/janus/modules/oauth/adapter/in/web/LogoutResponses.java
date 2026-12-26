package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.application.dto.logout.LogoutOutcome;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.infrastructure.web.page.Pages;
import org.janus.shared.infrastructure.web.page.SessionCookie;

import java.util.Objects;

/**
 * Answers a browser that comes from an application to log out.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LogoutResponses {

    private final Pages pages;
    private final SessionCookie cookie;

    /**
     * @param application who asks for it, when it is known
     * @param request     the parameters that the application sent
     * @param another     where the user goes to stay logged in
     * @param problem     why the user does not go back to the application
     */
    @CheckedTemplate(basePath = "oauth", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Logout(
            @Nullable OAuthClientEntity application,
            UserEntity user,
            String request,
            String another,
            @Nullable String problem
    ) implements TemplateInstance {
    }

    /**
     * @param query     the parameters that the application sent
     * @param afterForm whether the user answered a question
     */
    Response of(LogoutOutcome outcome, String query, boolean afterForm) {
        return switch (outcome) {
            case LogoutOutcome.LoggedOut(String goesTo) -> Response.fromResponse(goesTo == null
                            ? pages.redirect("/logout")
                            : pages.leave("You are logged out", goesTo, afterForm))
                    .cookie(cookie.forget())
                    .build();
            case LogoutOutcome.ConfirmationNeeded needed -> pages.show(200, "Log out?", new Logout(
                    needed.client(),
                    needed.user(),
                    query,
                    Objects.requireNonNullElse(needed.goesTo(), "/account"),
                    needed.problem()));
        };
    }
}
