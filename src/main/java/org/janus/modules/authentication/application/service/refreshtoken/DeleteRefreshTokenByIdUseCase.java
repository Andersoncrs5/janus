package org.janus.modules.authentication.application.service.refreshtoken;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.refreshtoken.IDeleteRefreshTokenByIdUseCase;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteRefreshTokenByIdUseCase implements IDeleteRefreshTokenByIdUseCase {

    private final RefreshTokenRepository repository;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id) {
        return repository.deleteById(id) == 0
                ? Result.notFound("Refresh token not found with id: '" + id + "'")
                : Result.noContent();
    }
}
