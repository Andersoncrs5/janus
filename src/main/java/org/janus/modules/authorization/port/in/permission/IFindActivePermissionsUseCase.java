package org.janus.modules.authorization.port.in.permission;

import org.janus.modules.authorization.domain.entity.PermissionEntity;

import java.util.List;
import java.util.Set;

public interface IFindActivePermissionsUseCase {
    /**
     * @return the slugs, among these ones, of permissions that exist and are active
     */
    Set<String> execute(Set<String> slugs);

    /**
     * @return the active permissions with these slugs, in the order of the slugs
     */
    List<PermissionEntity> find(Set<String> slugs);
}
