package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.port.in.token.IIntrospectTokenUseCase;
import org.janus.shared.domain.result.Result;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class IntrospectTokenUseCase implements IIntrospectTokenUseCase {

    private static final String ACTIVE = "active";

    private final TokenReader tokens;
    private final ActiveGrants grants;
    private final ActiveApplications applications;
    private final AudiencePolicy audiences;
    private final Clock clock;

    @Override
    public Result<Map<String, Object>> execute(AuthenticatedClient caller, @Nullable String token) {
        if (caller.client().isPublic()) {
            return OAuthError.INVALID_CLIENT.because("Only an application that has a secret may ask about tokens");
        }
        if (token == null) {
            return OAuthError.INVALID_REQUEST.because("The parameter token is missing");
        }
        return Result.ok(tokens.read(token)
                .flatMap(issued -> switch (issued) {
                    case IssuedToken.Refresh(OAuthRefreshToken refreshToken) -> about(refreshToken);
                    case IssuedToken.OfUser(UUID grantId, Map<String, Object> claims) -> aboutUser(grantId, claims);
                    case IssuedToken.OfApplication(Map<String, Object> claims) -> aboutApplication(claims);
                })
                .filter(claims -> concerns(caller.client().getClientId(), claims))
                .orElseGet(() -> Map.of(ACTIVE, false)));
    }

    /**
     * Who asks about a token that is not theirs hears only that it is not good.
     */
    private static boolean concerns(String clientId, Map<String, Object> claims) {
        return clientId.equals(claims.get(TokenClaims.CLIENT_ID))
                || claims.containsKey(TokenClaims.AUDIENCE) && TokenClaims.audiencesOf(claims).contains(clientId);
    }

    private Optional<Map<String, Object>> about(OAuthRefreshToken token) {
        return Optional.of(token)
                .filter(found -> found.works(OffsetDateTime.now(clock)))
                .flatMap(found -> grants.find(found.grantId()))
                .map(active -> describe(Map.of(
                        TokenClaims.CLIENT_ID, active.client().getClientId(),
                        TokenClaims.SUBJECT, active.user().getId().toString(),
                        TokenClaims.EXPIRES_AT, token.expiresAt().toEpochSecond()
                ), active.allowedOf(active.grant().scopes())));
    }

    private Optional<Map<String, Object>> aboutUser(UUID grantId, Map<String, Object> claims) {
        return grants.find(grantId)
                .filter(active -> audiences.allows(active.client(), TokenClaims.audiencesOf(claims)))
                .map(active -> {
                    Set<String> scopes = active.allowedOf(TokenClaims.scopesOf(claims));
                    Object roles = active.aboutUser(scopes).get(TokenClaims.ROLES);
                    Map<String, Object> answer = describeAccessToken(claims, scopes);
                    answer.computeIfPresent(TokenClaims.ROLES, (_, _) -> roles);
                    return answer;
                });
    }

    private Optional<Map<String, Object>> aboutApplication(Map<String, Object> claims) {
        return applications.find(claims).map(application -> describeAccessToken(claims, application.scopes()));
    }

    /**
     * Only an access token has a {@code token_type}, so no API takes a refresh token for one.
     */
    private static Map<String, Object> describeAccessToken(Map<String, Object> claims, Set<String> scopes) {
        Map<String, Object> answer = describe(claims, scopes);
        answer.put("token_type", "Bearer");
        return answer;
    }

    /**
     * @param scopes what is left of what the token is for
     */
    private static Map<String, Object> describe(Map<String, Object> claims, Set<String> scopes) {
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put(ACTIVE, true);
        answer.putAll(claims);
        answer.remove(TokenClaims.SCOPE);
        if (!scopes.isEmpty()) {
            answer.put(TokenClaims.SCOPE, String.join(" ", new TreeSet<>(scopes)));
        }
        return answer;
    }
}
