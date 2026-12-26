package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;

public interface IIssueTokensUseCase {

    /**
     * Gives the first tokens of a session to the application that the user logged in with.
     */
    TokenResponse execute(OpenedSession opened);
}
