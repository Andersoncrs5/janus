package org.janus.modules.identity.port.in.user;

import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.Result;

public interface ICreateUserUseCase {

    /**
     * Creates the user and asks them to confirm the e-mail.
     */
    Result<UserEntity> execute(CreateUserDTO dto);

    /**
     * Creates a user whose e-mail needs no confirmation.
     */
    Result<UserEntity> withVerifiedEmail(CreateUserDTO dto);
}
