package org.janus.modules.authorization.port.out;

import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PermissionRepository extends GenericRepository<PermissionEntity, UUID> {
    Page<PermissionEntity> findAll(PermissionFilterDTO filter);

    Optional<PermissionEntity> findByName(String name);

    boolean existsByName(String name);

    boolean existsBySlug(String slug);

    /**
     * @return the slugs, among these ones, of permissions that exist and are active
     */
    Set<String> findActiveSlugs(Set<String> slugs);
}
