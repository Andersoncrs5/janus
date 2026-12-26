package org.janus.modules.identity.port.in.user;

import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * For another system that looks after the users, and does not ask them first. It has to check on its own what it may do
 * to whom.
 */
public interface IProvisionUsersUseCase {

    /**
     * Creates the user. They get a link to choose the password or to confirm the e-mail as soon as they are active,
     * unless somebody already made sure of the e-mail.
     */
    Result<UserEntity> create(CreateUserDTO dto, boolean active, boolean emailVerified);

    /**
     * Changes the e-mail now, and not when somebody opens a link. The old address hears about it.
     */
    Result<UserEntity> changeEmail(UUID userId, String email, boolean verified);

    /**
     * Lets the user log in again. Who never confirmed the e-mail gets a new link, because the old ones are gone.
     */
    Result<UserEntity> activate(UUID userId);

    /**
     * Ends everything that the user has open, and lets them not log in anymore.
     */
    Result<UserEntity> deactivate(UUID userId);
}
