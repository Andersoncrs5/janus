package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.rolepermission.IFindAllRolePermissionsByRoleIdUseCase;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAllRolePermissionsByRoleIdUseCase implements IFindAllRolePermissionsByRoleIdUseCase {

    private final RolePermissionRepository repository;

    @Override
    public Result<List<RolePermissionEntity>> execute(UUID roleId) {
        return Result.ok(repository.findAllByRoleId(roleId));
    }
}
