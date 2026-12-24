package org.janus.modules.authorization.port.in.permission;

import java.util.Set;

public interface IFindActivePermissionsUseCase {
    /**
     * @return the slugs, among these ones, of permissions that exist and are active
     */
    Set<String> execute(Set<String> slugs);
}
