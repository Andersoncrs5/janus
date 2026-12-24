package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.in.credential.IDeleteUserCredentialsByUserIdUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteUserCredentialsByUserIdUseCase implements IDeleteUserCredentialsByUserIdUseCase {

    private final UserCredentialsRepository repository;

    @Override
    @ResultTransaction
    public Result<UserCredentialsEntity> execute(UUID userId) {
        boolean deleted = repository.deleteByUserId(userId);

        if (!deleted) return Result.notFound("User not found");

        return Result.success();
    }

}
