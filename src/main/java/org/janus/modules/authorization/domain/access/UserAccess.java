package org.janus.modules.authorization.domain.access;

import org.janus.shared.domain.enums.permission.PermissionEffectEnum;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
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

    /**
     * What the user may do in any case. Nobody knows here whether a condition holds, so it never allows anything, and may
     * always deny.
     */
    public Set<String> permissions() {
        Set<String> permissions = permissionsOf(
                grant -> grant.effect() == PermissionEffectEnum.ALLOW && grant.conditions() == null);
        permissions.removeAll(permissionsOf(grant -> grant.effect() == PermissionEffectEnum.DENY));
        return permissions;
    }

    public boolean can(String permission) {
        return permissions().contains(permission);
    }

    public boolean hasRole(String slug) {
        return roles.contains(slug);
    }

    private Set<String> permissionsOf(Predicate<Grant> wanted) {
        return grants.stream().filter(wanted).map(Grant::permission).collect(Collectors.toCollection(TreeSet::new));
    }
}
