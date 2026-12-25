package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.shared.infrastructure.properties.DeviceProperties;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;

import java.time.OffsetDateTime;

/**
 * What the browser gets when somebody showed who they are, whatever they did it with.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LoginAnswers {

    private static final Link CONFIRM_EMAIL = new Link("Send me another link", "/confirm-email");

    private final CurrentBrowser browser;
    private final Pages pages;
    private final DeviceProperties devices;

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record LoginCode(Visit visit, String mfaToken, @Nullable String problem, @Nullable Long trustedDays)
            implements TemplateInstance {
    }

    Response to(LoginOutcome outcome, Visit visit) {
        return switch (outcome) {
            case LoginOutcome.Authenticated(OpenedSession opened) -> enter(opened, visit);
            case LoginOutcome.SecondFactorRequired(String mfaToken, OffsetDateTime _) ->
                    askForCode(200, visit, mfaToken, null);
            case LoginOutcome.EmailNotVerified() -> askToConfirmEmail();
        };
    }

    Response enter(OpenedSession opened, Visit visit) {
        return Response.fromResponse(pages.goOn("You are logged in", visit.next()))
                .cookie(browser.keep(opened, visit.stay()))
                .build();
    }

    Response askForCode(int status, Visit visit, String mfaToken, @Nullable String problem) {
        return pages.show(status, "Enter your code", new LoginCode(visit, mfaToken, problem, trustedDays()));
    }

    /**
     * @return for how long a browser may need no code, {@code null} where each login does
     */
    @Nullable
    private Long trustedDays() {
        return devices.trust().enabled() ? devices.trust().lifetime().toDays() : null;
    }

    Response askToConfirmEmail() {
        return pages.notice(403, "Confirm your e-mail",
                "We sent you a link when you registered. Open it, and then log in again.", CONFIRM_EMAIL);
    }
}
