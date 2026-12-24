package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface ILoginUseCase {

    /**
     * Opens a session for who knows the password, unless the user has a second factor and still has to give it.
     */
    Result<LoginOutcome> execute(LoginUserDTO dto, ClientInfo client);
}
