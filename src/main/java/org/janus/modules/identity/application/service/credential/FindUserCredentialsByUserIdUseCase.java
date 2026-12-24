package org.janus.modules.identity.application.service.credential;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.in.credential.IFindUserCredentialsByUserIdUseCase;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.result.Result;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindUserCredentialsByUserIdUseCase implements IFindUserCredentialsByUserIdUseCase {

    private final UserCredentialsRepository repository;

    @Override
    public Result<UserCredentialsEntity> execute(UUID userId) {
        Optional<UserCredentialsEntity> credentials = repository.findByUserId(userId);

        return credentials.map(Result::success)
                .orElseGet(() -> Result.notFound("User credentials not found"));

    }
}