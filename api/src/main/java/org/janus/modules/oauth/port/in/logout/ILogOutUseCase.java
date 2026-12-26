package org.janus.modules.oauth.port.in.logout;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.oauth.application.dto.logout.LogoutOutcome;
import org.janus.modules.oauth.application.dto.logout.LogoutRequest;

/**
 * Logs a user out of Janus because an application asks for it.
 */
public interface ILogOutUseCase {

    /**
     * Ends the login that the application shows. When it is not the one of the browser, the user has to decide.
     *
     * @param opened the login of the browser, if there is one
     */
    LogoutOutcome execute(LogoutRequest request, @Nullable OpenedSession opened);

    /**
     * Ends the login of the browser, and the one that the application shows, because the user said so.
     */
    LogoutOutcome confirm(LogoutRequest request, @Nullable OpenedSession opened);
}
