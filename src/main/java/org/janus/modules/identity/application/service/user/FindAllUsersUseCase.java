package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindAllUsersUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.abac.PermissionsAllowed;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAllUsersUseCase implements IFindAllUsersUseCase {

    private final UserRepository repository;

    @Override
    @PermissionsAllowed("users:read")
    public Result<Page<UserEntity>> execute(UserFilterDTO filter) {
        return Result.ok(repository.findAll(filter));
    }
}
