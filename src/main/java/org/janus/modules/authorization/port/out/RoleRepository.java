package org.janus.modules.authorization.port.out;

import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends GenericRepository<RoleEntity, UUID> {
    Page<RoleEntity> findAll(RoleFilterDTO filter);
    Optional<RoleEntity> findBySlug(String slug);

    Optional<RoleEntity> findByName(String name);

    boolean existsByName(String name);

    /**
     * @return the roles that everybody in the group has, also the ones that are turned off, by their slug
     */
    List<RoleEntity> findByGroupId(UUID groupId);
}
