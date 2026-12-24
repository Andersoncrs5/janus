package org.janus.modules.authentication.application.service.refreshtoken;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.in.refreshtoken.IFindRefreshTokenByHashUseCase;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.shared.domain.result.Result;

@ApplicationScoped
@RequiredArgsConstructor
public class FindRefreshTokenByHashUseCase implements IFindRefreshTokenByHashUseCase {

    private final RefreshTokenRepository repository;

    @Override
    public Result<RefreshTokenEntity> execute(String tokenHash) {
        return repository.findByTokenHash(tokenHash)
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Refresh token not found"));
    }
}
