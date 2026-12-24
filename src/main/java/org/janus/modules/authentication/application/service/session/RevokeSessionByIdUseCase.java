package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IRevokeSessionByIdUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RevokeSessionByIdUseCase implements IRevokeSessionByIdUseCase {

    private final SessionRepository repository;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID sessionId, UUID userId) {
        SessionEntity session = repository.findBySessionIdAndUserId(sessionId, userId).orElse(null);
        if (session == null) {
            return Result.notFound("Session not found");
        }
        if (Boolean.TRUE.equals(session.getIsRevoked())) {
            return Result.badRequest("Session is already revoked");
        }
        repository.revokeById(sessionId);
        return Result.noContent();
    }
}
