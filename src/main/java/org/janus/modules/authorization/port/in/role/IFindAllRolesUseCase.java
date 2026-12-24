package org.janus.modules.authorization.port.in.role;

import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.security.abac.PermissionsAllowed;

public interface IFindAllRolesUseCase {
    @PermissionsAllowed("roles:read")
    Page<RoleEntity> execute(RoleFilterDTO dto);
}
