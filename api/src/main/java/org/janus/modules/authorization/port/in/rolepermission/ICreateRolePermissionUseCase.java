package org.janus.modules.authorization.port.in.rolepermission;

import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

public interface ICreateRolePermissionUseCase {

    Result<RolePermissionEntity> execute(CreateRolePermissionDTO dto, Caller operator);
}
