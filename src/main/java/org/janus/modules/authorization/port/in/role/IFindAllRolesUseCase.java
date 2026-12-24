package org.janus.modules.authorization.port.in.role;

import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.shared.domain.page.Page;

public interface IFindAllRolesUseCase {
    Page<RoleEntity> execute(RoleFilterDTO dto);
}
