package org.janus.modules.authorization.port.in.permission;

import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.shared.domain.page.Page;

public interface IFindAllPermissionsUseCase {
    Page<PermissionEntity> execute(PermissionFilterDTO dto);
}
