package org.janus.modules.authorization.port.out;

import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.List;
import java.util.UUID;

public interface UserRoleRepository extends GenericRepository<UserRoleEntity, UUID> {

    List<RoleEntity> findRolesByUserId(UUID userId);

    boolean existsByUserIdAndRoleId(UUID userId, UUID roleId);

    boolean existsActiveByUserIdAndRoleId(UUID userId, UUID roleId);
}
