package org.janus.modules.authorization.port.in.rolepermission;

import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.abac.PermissionsAllowed;

import java.util.UUID;

public interface ICreateRolePermissionUseCase {
    @PermissionsAllowed("role-permissions:create")
    Result<RolePermissionEntity> execute(CreateRolePermissionDTO dto, UUID assignedBy);
}
