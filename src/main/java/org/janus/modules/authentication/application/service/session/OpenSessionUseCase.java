package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserAccessUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;

@ApplicationScoped
@RequiredArgsConstructor
public class OpenSessionUseCase implements IOpenSessionUseCase {

    private final SessionRepository sessions;
    private final IRevokeAllUserAccessUseCase revokeAllUserAccess;
    private final SessionTokens tokens;
    private final SessionProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<TokenResponse> execute(UserEntity user, ClientInfo client) {
        if (!user.getIsActive()) {
            return Result.forbidden("This account is not active");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        return revokeAllUserAccess.execute(user.getId()).flatMap(revoked -> {
            SessionEntity session = sessions.insert(SessionEntity.builder()
                    .userId(user.getId())
                    .ipAddress(client.ipAddress())
                    .userAgent(client.userAgent())
                    .lastUsedAt(now)
                    .expiresAt(now.plus(properties.lifetime()))
                    .build());
            return Result.ok(tokens.issue(session, user));
        });
    }
}
