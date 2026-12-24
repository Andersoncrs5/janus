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
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.modules.oauth.domain.scope.UserClaims;
import org.janus.modules.oauth.port.in.token.IReadUserInfoUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ReadUserInfoUseCase implements IReadUserInfoUseCase {

    private final ITokenSigner tokenSigner;
    private final ActiveGrants grants;
    private final IResolveSessionAccessUseCase resolveAccess;
    private final TokenProperties properties;

    @Override
    public Result<Map<String, Object>> execute(String accessToken) {
        Map<String, Object> claims =
                tokenSigner.verify(TokenType.ACCESS, properties.issuer(), accessToken).orElse(Map.of());
        return Optional.ofNullable((String) claims.get(UserTokenIssuer.GRANT_ID))
                .flatMap(grantId -> grants.find(UUID.fromString(grantId)))
                .map(active -> claimsFor(active, (String) claims.get(TokenClaims.SCOPE)))
                .orElseGet(() -> OAuthError.INVALID_TOKEN.because("The access token is wrong, or it ended"));
    }

    private Result<Map<String, Object>> claimsFor(ActiveGrant active, @Nullable String scope) {
        Set<String> scopes = scope == null ? new HashSet<>() : new HashSet<>(List.of(scope.split(" ")));
        scopes.retainAll(active.client().getScopes());
        if (!scopes.contains(OidcScope.OPENID.getValue())) {
            return OAuthError.INSUFFICIENT_SCOPE.because("The access token needs the scope openid");
        }
        UserEntity user = active.user();
        UserAccess access = resolveAccess.execute(user.getId(), active.grant().authentication()).access();
        return Result.ok(UserClaims.of(user, access.roles(), scopes));
    }
}
