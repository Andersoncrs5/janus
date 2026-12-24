package org.janus.modules.oauth.adapter.in.web;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.sso.port.in.session.IManageBrowserSessionsUseCase;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.page.SessionCookie;

/**
 * Knows who is logged in in the browser that an application sent here.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class BrowserLogin {

    private final IManageBrowserSessionsUseCase browserSessions;
    private final SessionCookie cookie;
    private final CurrentClient client;
    private final RequestCaller requestCaller;

    /**
     * @return the session of the browser. What the request does from then on is recorded as done by this user
     */
    @Nullable
    OpenedSession session() {
        OpenedSession opened = cookie.token()
                .flatMap(token -> browserSessions.resume(token, client.info()))
                .orElse(null);
        if (opened != null) {
            requestCaller.setCaller(opened.toCaller());
        }
        return opened;
    }
}
