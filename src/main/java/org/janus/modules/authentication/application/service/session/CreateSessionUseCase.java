package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.session.CreateSessionDTO;
import org.janus.modules.authentication.application.mapper.SessionMapper;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.ICreateSessionUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateSessionUseCase implements ICreateSessionUseCase {

    private final SessionRepository repository;
    private final SessionMapper mapper;

    @Override
    @ResultTransaction
    public Result<SessionEntity> execute(CreateSessionDTO dto) {
        SessionEntity session = mapper.toEntity(dto);
        session.setIsRevoked(false);
        session.addTime(dto.durationInMinutes());
        return guard(() -> Result.created(repository.insert(session)), Map.of(
                "fk_sessions_user", Result.notFound("User not found with id: '" + dto.userId() + "'")));
    }
}
