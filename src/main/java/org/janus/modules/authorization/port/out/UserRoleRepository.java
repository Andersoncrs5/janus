package org.janus.modules.authorization.port.out;

import org.janus.modules.authorization.application.dto.userrole.UserRoleFilterDTO;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.util.UUID;

public interface UserRoleRepository extends GenericRepository<UserRoleEntity, UUID> {

    Page<UserRoleEntity> findAll(UserRoleFilterDTO filter);

    boolean existsByUserIdAndRoleId(UUID userId, UUID roleId);

    boolean existsActiveByUserIdAndRoleId(UUID userId, UUID roleId);
}
