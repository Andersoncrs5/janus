package org.janus.modules.identity.port.in.user;

import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IUpdateUserUseCase {
    Result<UserEntity> execute(UUID id, UpdateUserDTO dto);
}
