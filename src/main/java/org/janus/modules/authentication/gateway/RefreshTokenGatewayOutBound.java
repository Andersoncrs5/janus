package org.janus.modules.authentication.gateway;

import jakarta.enterprise.context.Dependent;
import org.janus.modules.authentication.port.in.refreshtoken.ICreateRefreshTokenUseCase;

@Dependent
public record RefreshTokenGatewayOutBound(
        ICreateRefreshTokenUseCase CreateRefreshToken
) {
}
