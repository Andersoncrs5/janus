package org.janus.modules.authorization.port.in.userrole;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IDeleteUserRoleByIdUseCase {

    Result<Void> execute(UUID id, UUID operatorId);
}
