package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.session.IRefreshSessionUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;

@ApplicationScoped
@RequiredArgsConstructor
public class RefreshSessionUseCase implements IRefreshSessionUseCase {

    private final RefreshTokenRotation rotation;
    private final ReusedRefreshTokens reused;

    /**
     * Not one transaction: what a token that comes back does to its session must survive the refusal.
     */
    @Override
    public Result<TokenResponse> execute(String refreshToken, ClientInfo client) {
        String hash = SecretTokens.hash(refreshToken);
        Result<TokenResponse> result = rotation.rotate(hash, client);
        if (result.isFailure()) {
            reused.check(hash);
        }
        return result;
    }
}
