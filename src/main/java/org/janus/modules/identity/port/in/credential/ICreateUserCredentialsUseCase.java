package org.janus.modules.identity.port.in.credential;

import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface ICreateUserCredentialsUseCase {
    Result<UserCredentialsEntity> execute(CreateUserCredentialsDTO dto, UUID userId);
}
