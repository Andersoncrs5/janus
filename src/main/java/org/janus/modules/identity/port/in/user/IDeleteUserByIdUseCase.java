package org.janus.modules.identity.port.in.user;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IDeleteUserByIdUseCase {
    Result<Void> execute(UUID id);
}
