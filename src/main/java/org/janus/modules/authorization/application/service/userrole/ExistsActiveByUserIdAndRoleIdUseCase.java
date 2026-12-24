package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.userrole.IExistsActiveByUserIdAndRoleIdUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ExistsActiveByUserIdAndRoleIdUseCase implements IExistsActiveByUserIdAndRoleIdUseCase {
    private final UserRoleRepository repository;

    @Override
    public Result<Boolean> execute(UUID userId, UUID roleId) {
        return Result.success(repository.existsActiveByUserIdAndRoleId(userId, roleId));
    }
}
