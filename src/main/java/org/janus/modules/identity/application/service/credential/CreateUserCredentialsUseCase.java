package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.mapper.UserCredentialsMapper;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.enums.PasswordAlgorithmEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateUserCredentialsUseCase implements ICreateUserCredentialsUseCase {

    private final UserCredentialsRepository repository;
    private final UserCredentialsMapper mapper;
    private final PasswordEncoderPort passwordEncoder;

    @Override
    @ResultTransaction
    public Result<UserCredentialsEntity> execute(CreateUserCredentialsDTO dto, UUID userId) {
        UserCredentialsEntity credentials = mapper.toEntity(dto);
        credentials.setUserId(userId);
        credentials.setPasswordHash(passwordEncoder.encode(dto.passwordHash()));
        credentials.setAlgorithm(PasswordAlgorithmEnum.ARGON2ID.getValue());
        return guard(() -> Result.success(repository.insert(credentials)), Map.of(
                "uk_user_credentials_active", Result.conflict("User already have one credential"),
                "fk_user_credentials_user", Result.notFound("User not found")));
    }
}
