package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Writes the tokens that an application gets from the login of a user.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class UserTokenIssuer {

    /**
     * What the token comes from, and ends with.
     */
    static final String GRANT_ID = "grant_id";

    private final ITokenSigner tokenSigner;
    private final IResolveSessionAccessUseCase resolveAccess;
    private final TokenProperties properties;

    /**
     * @param audience the API that the access token is for
     */
    public OAuthTokens issue(OAuthClientEntity client, UserGrant grant, UserEntity user, String audience) {
        UserAccess access = resolveAccess.execute(user.getId(), grant.authentication()).access();
        Set<String> scopes = scopesOf(client, grant, access);
        String scope = scopes.isEmpty() ? null : String.join(" ", scopes);
        Map<String, Object> claims = new HashMap<>(grant.authentication().toClaims());
        claims.put(TokenClaims.SUBJECT, user.getId().toString());
        claims.put(TokenClaims.CLIENT_ID, client.getClientId());
        claims.put(TokenClaims.AUDIENCE, audiencesOf(audience, scopes));
        claims.put(GRANT_ID, grant.id().toString());
        if (scope != null) {
            claims.put(TokenClaims.SCOPE, scope);
        }
        if (grant.sessionId() != null) {
            claims.put(TokenClaims.SESSION_ID, grant.sessionId().toString());
        }
        if (scopes.contains(OidcScope.ROLES.getValue())) {
            claims.put("roles", access.roles().stream().sorted().toList());
        }
        Duration lifetime = properties.accessLifetime();
        SignedToken token = tokenSigner.sign(TokenType.ACCESS, claims, lifetime);
        return new OAuthTokens(token.value(), "Bearer", lifetime.toSeconds(), scope);
    }

    /**
     * The user, or an operator, may have taken away since the login what the application got then.
     */
    private static Set<String> scopesOf(OAuthClientEntity client, UserGrant grant, UserAccess access) {
        Set<String> scopes = new TreeSet<>(grant.scopes());
        scopes.retainAll(client.getScopes());
        Set<String> missing = OidcScope.permissionsIn(scopes);
        missing.removeAll(access.permissions());
        scopes.removeAll(missing);
        return scopes;
    }

    /**
     * An application that wants to know who the user is asks Janus with the token, so it is for Janus too.
     */
    private List<String> audiencesOf(String audience, Set<String> scopes) {
        return scopes.contains(OidcScope.OPENID.getValue())
                ? Stream.of(audience, properties.issuer()).distinct().toList()
                : List.of(audience);
    }
}
