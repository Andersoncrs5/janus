package org.janus.modules.authorization.port.in.userrole;

import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface ICreateUserRoleUseCase {

    Result<UserRoleEntity> execute(CreateUserRoleDTO dto, UUID operatorId);
}
