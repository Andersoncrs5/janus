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

    /**
     * Creates a user who logs in with something else than a password, so nobody asks them to choose one.
     *
     * @param emailVerified whether somebody made sure of the e-mail. If not, the user has to confirm it
     */
    Result<UserEntity> withoutPassword(CreateUserDTO dto, boolean emailVerified);

    /**
     * Creates a user who may not log in yet, and hears nothing until somebody activates them.
     *
     * @param emailVerified whether somebody made sure of the e-mail
     */
    Result<UserEntity> inactive(CreateUserDTO dto, boolean emailVerified);
}
