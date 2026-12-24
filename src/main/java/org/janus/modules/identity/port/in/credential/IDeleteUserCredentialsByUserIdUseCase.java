package org.janus.modules.identity.port.in.credential;

import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IDeleteUserCredentialsByUserIdUseCase {
    Result<UserCredentialsEntity> execute(UUID userId);
}
