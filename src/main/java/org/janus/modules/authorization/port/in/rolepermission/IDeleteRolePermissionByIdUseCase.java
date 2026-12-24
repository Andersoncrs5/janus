package org.janus.modules.authorization.port.in.rolepermission;

import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

public interface IDeleteRolePermissionByIdUseCase {

    Result<Void> execute(UUID id, Caller operator);
}
