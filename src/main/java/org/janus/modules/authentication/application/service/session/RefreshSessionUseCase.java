package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.session.RefreshSessionDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IRefreshSessionUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

@ApplicationScoped
@RequiredArgsConstructor
public class RefreshSessionUseCase implements IRefreshSessionUseCase {

    private final SessionRepository repository;

    @Override
    @ResultTransaction
    public Result<SessionEntity> execute(RefreshSessionDTO dto) {
        SessionEntity session = repository.findBySessionIdAndUserId(dto.sessionId(), dto.userId()).orElse(null);
        if (session == null) {
            return Result.notFound("Session not found");
        }
        if (Boolean.TRUE.equals(session.getIsRevoked())) {
            return Result.badRequest("Session is already revoked");
        }
        session.addTime(dto.durationInMinutes());
        return Result.ok(repository.save(session));
    }
}
