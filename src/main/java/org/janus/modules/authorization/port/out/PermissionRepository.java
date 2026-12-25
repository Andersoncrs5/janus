package org.janus.modules.authorization.port.out;

import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PermissionRepository extends GenericRepository<PermissionEntity, UUID> {
    Page<PermissionEntity> findAll(PermissionFilterDTO filter);

    Optional<PermissionEntity> findByName(String name);

    boolean existsByName(String name);

    Optional<PermissionEntity> findBySlug(String slug);

    boolean existsBySlug(String slug);

    /**
     * @return the active permissions with these slugs, in the order of the slugs
     */
    List<PermissionEntity> findActive(Set<String> slugs);
}
