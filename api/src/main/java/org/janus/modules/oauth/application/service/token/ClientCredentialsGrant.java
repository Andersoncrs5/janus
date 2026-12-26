package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Gives an application a token to act for itself. There is no user, so it only gets permissions, and nothing to renew
 * the token with: its secret is enough.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ClientCredentialsGrant implements TokenGrant {

    static final String SECRET_ID = "secret_id";

    private final IFindActivePermissionsUseCase findPermissions;
    private final AudiencePolicy audiences;
    private final ISignTokensUseCase tokenSigner;
    private final TokenProperties properties;

    @Override
    public GrantType type() {
        return GrantType.CLIENT_CREDENTIALS;
    }

    @Override
    public Result<OAuthTokens> give(AuthenticatedClient authenticated, TokenRequest request) {
        OAuthClientEntity client = authenticated.client();
        Set<String> permissions = OidcScope.permissionsIn(client.getScopes());
        if (!permissions.containsAll(request.scopes())) {
            return OAuthError.INVALID_SCOPE.because("The application may not have all of these scopes for itself");
        }
        Set<String> scopes = findPermissions.execute(request.scopes().isEmpty() ? permissions : request.scopes());
        return audiences.audienceOf(client, request.resource())
                .map(audience -> issue(authenticated, audience, scopes));
    }

    private OAuthTokens issue(AuthenticatedClient authenticated, String audience, Set<String> scopes) {
        String clientId = authenticated.client().getClientId();
        String scope = scopes.isEmpty() ? null : String.join(" ", new TreeSet<>(scopes));
        Map<String, Object> claims = new HashMap<>();
        claims.put(TokenClaims.SUBJECT, clientId);
        claims.put(TokenClaims.CLIENT_ID, clientId);
        claims.put(TokenClaims.AUDIENCE, audience);
        claims.put(SECRET_ID, authenticated.secretId().toString());
        if (scope != null) {
            claims.put(TokenClaims.SCOPE, scope);
        }
        Duration lifetime = properties.accessLifetime();
        String token = tokenSigner.sign(TokenType.ACCESS, claims, lifetime).value();
        return OAuthTokens.builder()
                .accessToken(token).tokenType("Bearer").expiresIn(lifetime.toSeconds()).scope(scope).build();
    }
}
