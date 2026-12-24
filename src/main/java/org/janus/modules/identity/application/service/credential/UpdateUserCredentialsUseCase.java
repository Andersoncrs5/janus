package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.credential.UpdateUserCredentialsDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.in.credential.IUpdateUserCredentialsUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.enums.PasswordAlgorithmEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class UpdateUserCredentialsUseCase implements IUpdateUserCredentialsUseCase {

    private final UserCredentialsRepository repository;
    private final PasswordEncoderPort passwordEncoder;

    @Override
    @ResultTransaction
    public Result<UserCredentialsEntity> execute(UUID userId, UpdateUserCredentialsDTO dto) {
        UserCredentialsEntity credentials = repository.findByUserId(userId).orElse(null);
        if (credentials == null) {
            return Result.notFound("User credentials not found");
        }
        credentials.setPasswordHash(passwordEncoder.encode(dto.passwordHash()));
        credentials.setAlgorithm(PasswordAlgorithmEnum.ARGON2ID.getValue());
        return Result.success(repository.save(credentials));
    }
}
