package org.janus.modules.oauth.application.service.logout;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Issues the tokens that tell an application that a login of its user is over, as OpenID Connect Back-Channel
 * Logout 1.0, section 2.4, says.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class LogoutTokenIssuer {

    private static final Duration LIFETIME = Duration.ofMinutes(2);
    private static final Map<String, Object> EVENTS =
            Map.of("http://schemas.openid.net/event/backchannel-logout", Map.of());

    private final ISignTokensUseCase signer;

    public String issue(OAuthClientEntity client, ApplicationLogin login) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(TokenClaims.SUBJECT, login.userId().toString());
        claims.put(TokenClaims.AUDIENCE, client.getClientId());
        claims.put("events", EVENTS);
        if (login.sessionId() != null) {
            claims.put(TokenClaims.SESSION_ID, login.sessionId().toString());
        }
        return signer.sign(TokenType.LOGOUT, claims, LIFETIME).value();
    }
}
