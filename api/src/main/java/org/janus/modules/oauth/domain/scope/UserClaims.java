package org.janus.modules.oauth.domain.scope;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.TokenClaims;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What an application may know about a user, with the names of OpenID Connect (Core 1.0, section 5.1).
 */
public final class UserClaims {

    /**
     * All the ones that a token or an answer about a user may have.
     */
    public static final List<String> NAMES = List.of(TokenClaims.SUBJECT, "name", "preferred_username", "email",
            "email_verified", TokenClaims.ROLES, "auth_time", "amr", "acr", TokenClaims.SESSION_ID);

    private UserClaims() {
    }

    /**
     * @param roles  of the user
     * @param scopes what the user lets the application have
     */
    public static Map<String, Object> of(UserEntity user, Set<String> roles, Set<String> scopes) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(TokenClaims.SUBJECT, user.getId().toString());
        for (OidcScope scope : OidcScope.in(scopes)) {
            switch (scope) {
                case PROFILE -> {
                    claims.put("name", user.getFullName());
                    claims.put("preferred_username", user.getUsername());
                }
                case EMAIL -> {
                    claims.put("email", user.getEmail());
                    claims.put("email_verified", user.getIsEmailVerified());
                }
                case ROLES -> claims.put(TokenClaims.ROLES, roles.stream().sorted().toList());
                case OPENID, OFFLINE_ACCESS -> {
                }
            }
        }
        claims.values().removeIf(Objects::isNull);
        return claims;
    }
}
