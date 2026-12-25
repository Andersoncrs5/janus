package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Exchanges a refresh token that is still good.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RefreshTokenRotation {

    private final RefreshTokenRepository refreshTokens;
    private final SessionRepository sessions;
    private final IRecognizeDeviceUseCase devices;
    private final IFindUserByIdUseCase findUser;
    private final SessionTokens tokens;
    private final SessionProperties properties;
    private final Clock clock;

    @ResultTransaction
    public Result<TokenResponse> rotate(String tokenHash, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        RefreshTokenEntity token = refreshTokens.findUsableForUpdate(tokenHash, now).orElse(null);
        if (token == null) {
            return refused();
        }
        SessionEntity session = sessions
                .renew(token.getSessionId(), client, now, now.minus(properties.idleTimeout()))
                .orElse(null);
        if (session == null) {
            return refused();
        }
        UserEntity user = findUser.execute(token.getUserId()).getData();
        if (user == null || !user.getIsActive()) {
            return refused();
        }
        devices.see(session.getDeviceId(), client);
        return Result.ok(tokens.renew(token, session, user));
    }

    private static Result<TokenResponse> refused() {
        return Result.<TokenResponse>unauthorized("The refresh token is invalid or has expired")
                .withCode("invalid_refresh_token");
    }
}
