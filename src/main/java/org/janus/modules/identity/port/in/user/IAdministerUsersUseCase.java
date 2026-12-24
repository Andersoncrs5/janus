package org.janus.modules.identity.port.in.user;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * What an operator does with other users.
 */
public interface IAdministerUsersUseCase {

    Result<Void> setPassword(UUID userId, String password, UUID operatorId);
}
