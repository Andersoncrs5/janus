package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.refreshtoken.IRevokeAllRefreshTokensByUserIdUseCase;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserAccessUseCase;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserSessionsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RevokeAllUserAccessUseCase implements IRevokeAllUserAccessUseCase {

    private final IRevokeAllUserSessionsUseCase revokeAllUserSessions;
    private final IRevokeAllRefreshTokensByUserIdUseCase revokeAllRefreshTokens;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID userId) {
        return revokeAllRefreshTokens.execute(userId)
                .flatMap(tokens -> revokeAllUserSessions.execute(userId))
                .flatMap(sessions -> Result.ok());
    }
}
