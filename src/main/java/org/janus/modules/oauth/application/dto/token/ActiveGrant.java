package org.janus.modules.oauth.application.dto.token;

import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.modules.oauth.domain.scope.UserClaims;
import org.janus.shared.domain.security.Caller;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * What an application got from a user, when all of them are still good.
 *
 * @param access what the user may do now
 */
public record ActiveGrant(UserGrant grant, OAuthClientEntity client, UserEntity user, UserAccess access) {

    /**
     * @return what is left of these scopes, in alphabetical order. Since the login somebody may have taken some away
     * from the application, or a permission from the user
     */
    public Set<String> allowedOf(Set<String> scopes) {
        Set<String> allowed = new TreeSet<>(scopes);
        allowed.retainAll(client.getScopes());
        Set<String> missing = OidcScope.permissionsIn(allowed);
        missing.removeAll(access.permissions());
        allowed.removeAll(missing);
        return allowed;
    }

    /**
     * @param claims of an access token
     */
    public Caller toCaller(Map<String, Object> claims) {
        Set<String> scopes = allowedOf(TokenClaims.scopesOf(claims));
        return Caller.builder()
                .type(Caller.Type.DELEGATED)
                .credentialId(grant.id())
                .userId(user.getId())
                .applicationId(client.getId())
                .roles(scopes.contains(OidcScope.ROLES.getValue()) ? access.roles() : Set.of())
                .permissions(OidcScope.permissionsIn(scopes))
                .loggedInAt(grant.authentication().at())
                .expiresAt(TokenClaims.expirationOf(claims))
                .build();
    }

    /**
     * @return what somebody with these scopes may know about the user
     */
    public Map<String, Object> aboutUser(Set<String> scopes) {
        return UserClaims.of(user, access.roles(), scopes);
    }
}
