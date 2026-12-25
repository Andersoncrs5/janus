package org.janus.modules.oauth.domain.scope;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * What OpenID Connect lets an application know about a user who logs in. Every other scope is the slug of a permission.
 */
@Getter
@RequiredArgsConstructor
public enum OidcScope implements EnumValue {
    OPENID("openid"),
    PROFILE("profile"),
    EMAIL("email"),
    ROLES("roles"),
    OFFLINE_ACCESS("offline_access");

    private final String value;

    public static boolean contains(String scope) {
        return EnumValue.find(OidcScope.class, scope).isPresent();
    }

    /**
     * @return the ones that are there, always in the same order
     */
    public static List<OidcScope> in(Collection<String> scopes) {
        return Arrays.stream(values()).filter(known -> scopes.contains(known.value)).toList();
    }

    /**
     * @return the scopes that are permissions, in alphabetical order
     */
    public static Set<String> permissionsIn(Collection<String> scopes) {
        return scopes.stream().filter(scope -> !contains(scope)).collect(Collectors.toCollection(TreeSet::new));
    }
}
