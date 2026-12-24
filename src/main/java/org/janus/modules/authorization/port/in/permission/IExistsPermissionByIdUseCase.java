package org.janus.modules.authorization.port.in.permission;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IExistsPermissionByIdUseCase {
    Result<Boolean> execute(UUID id);
}
