package org.janus.modules.authentication.port.in.loginattempt;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IDeleteLoginAttemptByIdUseCase {
    Result<Void> execute(UUID id);
}
