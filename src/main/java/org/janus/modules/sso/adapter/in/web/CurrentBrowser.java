package org.janus.modules.sso.adapter.in.web;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.NewCookie;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.sso.application.dto.BrowserToken;
import org.janus.modules.sso.port.in.IManageBrowserSessionsUseCase;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.page.DeviceCookie;
import org.janus.shared.infrastructure.web.page.SessionCookie;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Knows who is logged in in the browser that makes the current request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CurrentBrowser {

    private final IManageBrowserSessionsUseCase browserSessions;
    private final SessionCookie cookie;
    private final DeviceCookie deviceCookie;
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
     * @return the cookie that lets the browser go on with the session, instead of the one that it had, and the one that
     *         tells it apart from others at the next login
     */
    NewCookie[] keep(OpenedSession opened, boolean staysLoggedIn) {
        BrowserToken token = browserSessions.open(opened, staysLoggedIn, cookie.token().orElse(null));
        return Stream.concat(
                        Stream.of(cookie.with(token.value(), token.expiresAt())),
                        Optional.ofNullable(opened.deviceToken()).or(deviceCookie::token).map(deviceCookie::with).stream())
                .toArray(NewCookie[]::new);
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
