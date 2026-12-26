package org.janus.modules.authorization.port.in.group;

import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.List;
import java.util.UUID;

/**
 * Decides which roles everybody in a group has.
 */
public interface IManageGroupRolesUseCase {

    Result<List<RoleEntity>> findAll(UUID groupId);

    /**
     * It is fine when the group already gives it.
     */
    Result<Void> give(UUID groupId, UUID roleId, Caller operator);

    Result<Void> take(UUID groupId, UUID roleId, Caller operator);
}
