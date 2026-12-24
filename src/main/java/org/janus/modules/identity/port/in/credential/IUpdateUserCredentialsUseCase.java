package org.janus.modules.identity.port.in.credential;

import org.janus.modules.identity.application.dto.credential.UpdateUserCredentialsDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.abac.PermissionsAllowed;

import java.util.UUID;

public interface IUpdateUserCredentialsUseCase {
    @PermissionsAllowed("users:update")
    Result<UserCredentialsEntity> execute(UUID userId, UpdateUserCredentialsDTO dto);
}
