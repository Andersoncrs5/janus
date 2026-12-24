package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.modules.oauth.domain.scope.UserClaims;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.time.Duration;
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
    private final IdTokenIssuer idTokens;
    private final RefreshTokenIssuer refreshTokens;
    private final IResolveSessionAccessUseCase resolveAccess;
    private final TokenProperties properties;

    /**
     * @param audience the API that the access token is for
     * @param wanted   what the application wants now, which may be less than what it got from the user
     * @param nonce    what the application sent with the browser, for the ID token
     */
    public OAuthTokens issue(ActiveGrant active, String audience, Set<String> wanted, @Nullable String nonce) {
        UserGrant grant = active.grant();
        OAuthClientEntity client = active.client();
        UserEntity user = active.user();
        UserAccess access = resolveAccess.execute(user.getId(), grant.authentication()).access();
        Set<String> scopes = scopesOf(client, wanted, access);
        String scope = scopes.isEmpty() ? null : String.join(" ", scopes);
        Map<String, Object> aboutUser = UserClaims.of(user, access.roles(), scopes);
        Map<String, Object> claims = grant.toClaims();
        claims.put(TokenClaims.SUBJECT, user.getId().toString());
        claims.put(TokenClaims.CLIENT_ID, client.getClientId());
        claims.put(TokenClaims.AUDIENCE, audiencesOf(audience, scopes));
        claims.put(GRANT_ID, grant.id().toString());
        if (scope != null) {
            claims.put(TokenClaims.SCOPE, scope);
        }
        if (aboutUser.containsKey(TokenClaims.ROLES)) {
            claims.put(TokenClaims.ROLES, aboutUser.get(TokenClaims.ROLES));
        }
        Duration lifetime = properties.accessLifetime();
        String token = tokenSigner.sign(TokenType.ACCESS, claims, lifetime).value();
        return OAuthTokens.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresIn(lifetime.toSeconds())
                .scope(scope)
                .refreshToken(client.uses(GrantType.REFRESH_TOKEN) ? refreshTokens.issue(grant) : null)
                .idToken(scopes.contains(OidcScope.OPENID.getValue())
                        ? idTokens.issue(client, grant, aboutUser, token, nonce)
                        : null)
                .build();
    }

    /**
     * The user, or an operator, may have taken away since the login what the application got then.
     */
    private static Set<String> scopesOf(OAuthClientEntity client, Set<String> wanted, UserAccess access) {
        Set<String> scopes = new TreeSet<>(wanted);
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
