package org.janus.modules.authentication.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Writes the access token of a session. The roles and permissions in it are for the services that verify the token on
 * their own: Janus itself looks at the ones in force.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AccessTokenIssuer {

    private final ISignTokensUseCase tokenSigner;
    private final TokenProperties properties;
    private final Clock clock;

    public SignedToken issue(UserEntity user, SessionEntity session, UserAccess access) {
        Map<String, Object> claims = new HashMap<>(session.getAuthentication().toClaims());
        claims.put(TokenClaims.SUBJECT, user.getId().toString());
        claims.put(TokenClaims.AUDIENCE, properties.audience());
        claims.put(TokenClaims.SESSION_ID, session.getId().toString());
        claims.put("email", user.getEmail());
        claims.put("nickname", user.getUsername());
        claims.put("groups", sorted(access.roles()));
        claims.put("permissions", sorted(access.permissions()));
        if (session.getOperatorId() != null) {
            claims.put(TokenClaims.ACTOR, Map.of(TokenClaims.SUBJECT, session.getOperatorId().toString()));
        }
        return tokenSigner.sign(TokenType.ACCESS, claims, lifetimeIn(session));
    }

    /**
     * No token outlives its session.
     */
    private Duration lifetimeIn(SessionEntity session) {
        Duration left = Duration.between(OffsetDateTime.now(clock), session.getExpiresAt());
        return left.compareTo(properties.accessLifetime()) < 0 ? left : properties.accessLifetime();
    }

    private static List<String> sorted(Set<String> slugs) {
        return slugs.stream().sorted().toList();
    }
}
