package org.janus.modules.authorization.port.in.userrole;

import org.janus.modules.authorization.application.dto.userrole.UserRoleFilterDTO;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

public interface IFindAllUserRolesUseCase {
    Result<Page<UserRoleEntity>> execute(UserRoleFilterDTO filter);
}
