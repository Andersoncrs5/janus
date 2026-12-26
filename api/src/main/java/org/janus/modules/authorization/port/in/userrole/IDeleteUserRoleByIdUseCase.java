package org.janus.modules.authorization.port.in.userrole;

import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

public interface IDeleteUserRoleByIdUseCase {

    Result<Void> execute(UUID id, Caller operator);
}
