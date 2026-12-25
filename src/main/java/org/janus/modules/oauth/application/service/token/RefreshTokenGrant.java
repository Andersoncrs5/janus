package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.OAuthProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Set;

/**
 * Gives an application the next tokens of a login (RFC 6749, section 6). Each refresh token gives way to another one,
 * so Janus notices when two have the same (RFC 9700, section 4.14).
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RefreshTokenGrant implements TokenGrant {

    private final OAuthRefreshTokenRepository refreshTokens;
    private final ActiveGrants grants;
    private final AudiencePolicy audiences;
    private final UserTokenIssuer tokens;
    private final OAuthProperties properties;
    private final Clock clock;

    @Override
    public GrantType type() {
        return GrantType.REFRESH_TOKEN;
    }

    /**
     * A token that comes back ends the grant although the answer is a failure, which must not undo it.
     */
    @Override
    @ResultTransaction(keepsRefusals = true)
    public Result<OAuthTokens> give(AuthenticatedClient authenticated, TokenRequest request) {
        if (request.refreshToken() == null) {
            return OAuthError.INVALID_REQUEST.because("The parameter refresh_token is missing");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        String hash = SecretTokens.hash(request.refreshToken());
        OAuthRefreshToken token = refreshTokens.findForUpdate(hash).orElse(null);
        ActiveGrant active = token == null ? null : grants.find(token.grantId())
                .filter(found -> found.client().getId().equals(authenticated.client().getId()))
                .orElse(null);
        boolean stolen = active != null && token.cameBack(now, properties.reuseLeeway());
        if (stolen) {
            grants.endStolen(token.grantId());
        }
        if (active == null || stolen || !token.expiresAt().isAfter(now)) {
            return OAuthError.INVALID_GRANT.because("The refresh token is wrong or too old, or the login ended");
        }
        UserGrant grant = active.grant();
        return scopesOf(grant, request.scopes())
                .flatMap(scopes -> audiences.audienceOf(active.client(), grant.resource(), request.resource())
                        .map(audience -> {
                            refreshTokens.use(hash, now);
                            grants.use(grant);
                            return tokens.issue(active, audience, scopes, null);
                        }));
    }

    private static Result<Set<String>> scopesOf(UserGrant grant, Set<String> wanted) {
        return grant.scopes().containsAll(wanted)
                ? Result.ok(wanted.isEmpty() ? grant.scopes() : wanted)
                : OAuthError.INVALID_SCOPE.because("The user did not allow this much");
    }
}
