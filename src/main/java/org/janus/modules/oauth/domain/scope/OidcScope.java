package org.janus.modules.oauth.domain.scope;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * What OpenID Connect lets an application know about a user who logs in. Every other scope is the slug of a permission.
 */
@Getter
@RequiredArgsConstructor
public enum OidcScope {
    OPENID("openid"),
    PROFILE("profile"),
    EMAIL("email"),
    ROLES("roles"),
    OFFLINE_ACCESS("offline_access");

    private final String value;

    public static boolean contains(String scope) {
        return Arrays.stream(values()).anyMatch(known -> known.value.equals(scope));
    }

    /**
     * @return the scopes that are permissions, in alphabetical order
     */
    public static Set<String> permissionsIn(Collection<String> scopes) {
        return scopes.stream().filter(scope -> !contains(scope)).collect(Collectors.toCollection(TreeSet::new));
    }
}
