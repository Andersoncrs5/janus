package org.janus.modules.authentication.port.in.refreshtoken;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IRevokeAllRefreshTokensByUserIdUseCase {
    Result<Integer> execute(UUID userId);
}