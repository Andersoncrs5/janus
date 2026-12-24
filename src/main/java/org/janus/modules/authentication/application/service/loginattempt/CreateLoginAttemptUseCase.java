package org.janus.modules.authentication.application.service.loginattempt;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.loginattempt.CreateLoginAttemptDTO;
import org.janus.modules.authentication.application.mapper.LoginAttemptMapper;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.in.loginattempt.ICreateLoginAttemptUseCase;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;
import java.util.Locale;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateLoginAttemptUseCase implements ICreateLoginAttemptUseCase {

    private final LoginAttemptRepository repository;
    private final LoginAttemptMapper mapper;

    @Override
    @ResultTransaction
    public Result<LoginAttemptEntity> execute(CreateLoginAttemptDTO dto, UUID userId) {
        LoginAttemptEntity attempt = mapper.toEntity(dto);
        attempt.setUserId(userId);
        if (dto.emailAttempted() != null) {
            attempt.setEmailAttempted(dto.emailAttempted().strip().toLowerCase(Locale.ROOT));
        }
        return guard(() -> Result.created(repository.insert(attempt)), Map.of(
                "fk_login_attempts_user", Result.notFound("User not found with id: '" + userId + "'"),
                "ck_login_attempts_identifier_required",
                Result.badRequest("At least user ID or email attempted must be provided")));
    }
}
