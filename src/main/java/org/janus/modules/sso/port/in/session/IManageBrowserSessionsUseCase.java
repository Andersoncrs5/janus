package org.janus.modules.sso.port.in.session;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.sso.application.dto.session.BrowserToken;
import org.janus.shared.domain.client.ClientInfo;

import java.util.Optional;

public interface IManageBrowserSessionsUseCase {

    /**
     * Lets a browser go on with a session.
     *
     * @param staysLoggedIn whether the user wants that after the browser closes too
     * @param replaced      the token that the browser had until now, which stops working
     */
    BrowserToken open(OpenedSession opened, boolean staysLoggedIn, @Nullable String replaced);

    /**
     * Puts another token in the place of this one.
     */
    BrowserToken renew(String token, OpenedSession opened);

    /**
     * @return who is logged in with this token, unless the session is over
     */
    Optional<OpenedSession> resume(String token, ClientInfo client);

    /**
     * Ends the session, also for the applications that the user opened with it.
     */
    void end(String token);
}
