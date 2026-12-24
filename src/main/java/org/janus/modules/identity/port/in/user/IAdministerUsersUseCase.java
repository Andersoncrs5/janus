package org.janus.modules.identity.port.in.user;

import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * What an operator does with other users, of whom none can do more than the operator.
 */
public interface IAdministerUsersUseCase {

    Result<UserEntity> update(UUID userId, UpdateUserDTO dto, UUID operatorId);

    Result<Void> delete(UUID userId, UUID operatorId);

    Result<UserEntity> activate(UUID userId, UUID operatorId);

    /**
     * Ends the sessions of the user, who cannot log in until somebody activates them again.
     */
    Result<UserEntity> deactivate(UUID userId, UUID operatorId);

    Result<Void> setPassword(UUID userId, String password, UUID operatorId);

    /**
     * Sends a link to the new address, which the user gets once somebody uses the link.
     */
    Result<Void> changeEmail(UUID userId, String email, UUID operatorId);
}
