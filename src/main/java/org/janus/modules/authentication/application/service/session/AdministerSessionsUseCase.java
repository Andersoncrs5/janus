package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IAdministerSessionsUseCase;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerSessionsUseCase implements IAdministerSessionsUseCase {

    private final SessionRepository repository;
    private final IManageSessionsUseCase sessions;
    private final OperatorLimits limits;

    @Override
    public Page<SessionEntity> find(SessionFilterDTO filter) {
        return repository.findAll(filter);
    }

    @Override
    public Result<SessionEntity> findById(UUID sessionId) {
        return repository.findById(sessionId).map(Result::ok).orElseGet(AdministerSessionsUseCase::unknown);
    }

    @Override
    @ResultTransaction
    public Result<Void> end(UUID sessionId, Caller operator) {
        SessionEntity session = repository.findById(sessionId).orElse(null);
        if (session == null) {
            return unknown();
        }
        return limits.checkUser(session.getUserId(), operator)
                .flatMap(allowed -> sessions.end(session.getUserId(), sessionId));
    }

    @Override
    @ResultTransaction
    public Result<Integer> endAll(UUID userId, Caller operator) {
        return limits.checkUser(userId, operator)
                .flatMap(allowed -> Result.ok(sessions.endAll(userId)));
    }

    private static <T> Result<T> unknown() {
        return Result.notFound("Session not found");
    }
}
