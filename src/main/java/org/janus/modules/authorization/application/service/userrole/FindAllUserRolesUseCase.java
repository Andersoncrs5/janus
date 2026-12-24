package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.userrole.UserRoleFilterDTO;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.in.userrole.IFindAllUserRolesUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAllUserRolesUseCase implements IFindAllUserRolesUseCase {

    private final UserRoleRepository repository;

    @Override
    public Result<Page<UserRoleEntity>> execute(UserRoleFilterDTO filter) {
        return Result.ok(repository.findAll(filter));
    }
}
