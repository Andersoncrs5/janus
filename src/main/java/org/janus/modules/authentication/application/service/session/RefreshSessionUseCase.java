package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.in.session.IRefreshSessionUseCase;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class RefreshSessionUseCase implements IRefreshSessionUseCase {

    private final RefreshTokenRotation rotation;
    private final RefreshTokenRepository refreshTokens;
    private final SessionRepository sessions;
    private final SessionProperties properties;
    private final Clock clock;

    @Override
    public Result<TokenResponse> execute(String refreshToken, ClientInfo client) {
        String hash = SecretTokens.hash(refreshToken);
        Result<TokenResponse> result = rotation.rotate(hash, client);
        if (result.isFailure()) {
            endSessionOfReusedToken(hash);
        }
        return result;
    }

    /**
     * Two parties have a token that comes back after it was exchanged, and nothing tells which one is the user. Right
     * after the exchange it is more likely that the client sent it twice.
     */
    private void endSessionOfReusedToken(String hash) {
        OffsetDateTime accidentsSince = OffsetDateTime.now(clock).minus(properties.reuseLeeway());
        refreshTokens.findByTokenHash(hash)
                .filter(token -> token.getUsedAt() != null && token.getUsedAt().isBefore(accidentsSince))
                .map(RefreshTokenEntity::getSessionId)
                .filter(session -> sessions.revokeById(session) > 0)
                .ifPresent(session -> log.warn("Session {} ended: one of its refresh tokens came back", session));
    }
}
