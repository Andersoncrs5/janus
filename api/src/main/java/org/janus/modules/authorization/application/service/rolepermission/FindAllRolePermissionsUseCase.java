package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.rolepermission.IFindAllRolePermissionsUseCase;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAllRolePermissionsUseCase implements IFindAllRolePermissionsUseCase {

    private final RolePermissionRepository repository;

    @Override
    public Result<Page<RolePermissionEntity>> execute(RolePermissionFilterDTO filter) {
        return Result.ok(repository.findAll(filter));
    }
}
