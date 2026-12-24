package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserSessionsUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RevokeAllUserSessionsUseCase implements IRevokeAllUserSessionsUseCase {

    private final SessionRepository repository;

    @Override
    @ResultTransaction
    public Result<Integer> execute(UUID userId) {
        return Result.ok(repository.revokeAllByUserId(userId));
    }
}
