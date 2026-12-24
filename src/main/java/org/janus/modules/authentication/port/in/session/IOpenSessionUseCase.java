package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface IOpenSessionUseCase {

    /**
     * Opens a session for a user who has just proved who they are and answers with its tokens.
     */
    Result<TokenResponse> execute(UserEntity user, ClientInfo client);
}
