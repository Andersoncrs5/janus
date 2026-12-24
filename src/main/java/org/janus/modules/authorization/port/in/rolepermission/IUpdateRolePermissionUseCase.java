package org.janus.modules.authorization.port.in.rolepermission;

import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

public interface IUpdateRolePermissionUseCase {

    Result<RolePermissionEntity> execute(UpdateRolePermissionDTO dto, UUID id, Caller operator);
}
