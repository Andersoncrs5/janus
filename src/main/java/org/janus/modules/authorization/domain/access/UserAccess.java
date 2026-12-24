package org.janus.modules.authorization.domain.access;

import org.janus.shared.domain.enums.permission.PermissionEffectEnum;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * What a user may do right now: the roles in force and everything they allow or deny.
 * A DENY in any role wins over every ALLOW.
 *
 * @param roles slugs of the roles
 */
public record UserAccess(Set<String> roles, List<Grant> grants) {

    public static final UserAccess NONE = new UserAccess(Set.of(), List.of());

    public UserAccess {
        roles = Set.copyOf(roles);
        grants = List.copyOf(grants);
    }

    public Set<String> permissions() {
        Set<String> permissions = new TreeSet<>(having(PermissionEffectEnum.ALLOW));
        permissions.removeAll(having(PermissionEffectEnum.DENY));
        return permissions;
    }

    public boolean can(String permission) {
        return permissions().contains(permission);
    }

    public boolean hasRole(String slug) {
        return roles.contains(slug);
    }

    private Set<String> having(PermissionEffectEnum effect) {
        return grants.stream()
                .filter(grant -> grant.effect() == effect)
                .map(Grant::permission)
                .collect(Collectors.toSet());
    }
}
