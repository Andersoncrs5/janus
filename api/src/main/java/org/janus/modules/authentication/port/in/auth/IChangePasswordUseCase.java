package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IChangePasswordUseCase {

    /**
     * Changes the password of the user, which ends all their sessions.
     *
     * @return the tokens of a new session
     */
    Result<TokenResponse> execute(UUID userId, ChangePasswordDTO dto, ClientInfo client);
}
