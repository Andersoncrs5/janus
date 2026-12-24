package org.janus.modules.authentication.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.shared.infrastructure.properties.TokenProperties;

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

    static final String SESSION_ID = "sid";

    private final ITokenSigner tokenSigner;
    private final TokenProperties properties;

    public SignedToken issue(UserEntity user, SessionEntity session, UserAccess access) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", user.getId().toString());
        claims.put("aud", properties.audience());
        claims.put(SESSION_ID, session.getId().toString());
        claims.put("auth_time", session.getAuthentication().at().toEpochSecond());
        claims.put("amr", session.getAuthentication().references());
        claims.put("acr", session.getAuthentication().level().getReference());
        claims.put("email", user.getEmail());
        claims.put("nickname", user.getUsername());
        claims.put("groups", sorted(access.roles()));
        claims.put("permissions", sorted(access.permissions()));
        return tokenSigner.sign(TokenType.ACCESS, claims, properties.accessLifetime());
    }

    private static List<String> sorted(Set<String> slugs) {
        return slugs.stream().sorted().toList();
    }
}
