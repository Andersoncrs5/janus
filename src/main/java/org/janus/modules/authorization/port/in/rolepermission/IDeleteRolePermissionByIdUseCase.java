package org.janus.modules.authorization.port.in.rolepermission;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IDeleteRolePermissionByIdUseCase {

    Result<Void> execute(UUID id, UUID operatorId);
}
