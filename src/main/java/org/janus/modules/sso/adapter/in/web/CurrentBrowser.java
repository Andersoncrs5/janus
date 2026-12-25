package org.janus.modules.sso.adapter.in.web;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.NewCookie;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.sso.application.dto.session.BrowserToken;
import org.janus.modules.sso.port.in.session.IManageBrowserSessionsUseCase;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.page.SessionCookie;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Knows who is logged in in the browser that makes the current request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CurrentBrowser {

    private final IManageBrowserSessionsUseCase browserSessions;
    private final SessionCookie cookie;
    private final CurrentClient client;
    private final RequestCaller requestCaller;
    private final SessionProperties properties;
    private final Clock clock;

    /**
     * Finds the session of the browser. What the request does from then on is recorded as done by this user.
     */
    Optional<OpenedSession> session() {
        Optional<OpenedSession> session = cookie.token()
                .flatMap(token -> browserSessions.resume(token, client.info()));
        session.ifPresent(opened -> requestCaller.setCaller(opened.toCaller()));
        return session;
    }

    /**
     * @return whether the user logged in a short time ago, as a sensitive change needs
     */
    boolean isRecent(OpenedSession opened) {
        return opened.session().getAuthentication().at().plus(properties.recentLogin())
                .isAfter(OffsetDateTime.now(clock));
    }

    /**
     * @return the cookie that lets the browser go on with the session, instead of the one that it had
     */
    NewCookie keep(OpenedSession opened, boolean staysLoggedIn) {
        BrowserToken token = browserSessions.open(opened, staysLoggedIn, cookie.token().orElse(null));
        return cookie.with(token.value(), token.expiresAt());
    }

    /**
     * @return the cookie that takes the place of the one that the browser has, because the session is worth more now
     */
    NewCookie renew(OpenedSession opened) {
        BrowserToken token = browserSessions.renew(cookie.token().orElseThrow(), opened);
        return cookie.with(token.value(), token.expiresAt());
    }

    /**
     * Ends the session.
     *
     * @return what makes the browser forget it
     */
    NewCookie end() {
        cookie.token().ifPresent(browserSessions::end);
        return cookie.forget();
    }
}
