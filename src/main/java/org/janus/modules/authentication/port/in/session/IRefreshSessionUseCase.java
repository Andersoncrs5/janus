package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface IRefreshSessionUseCase {

    /**
     * Exchanges a refresh token for new tokens. Each one works once: one that comes back later means that somebody
     * else has it, and ends the session.
     */
    Result<TokenResponse> execute(String refreshToken, ClientInfo client);
}
