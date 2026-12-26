package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.OAuthRefreshTokenRepository;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.OAuthProperties;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Gives applications what they change for the next tokens. Only its hash is stored.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RefreshTokenIssuer {

    private final OAuthRefreshTokenRepository repository;
    private final SessionProperties sessions;
    private final OAuthProperties properties;
    private final Clock clock;

    /**
     * @return a token that works for as long as the application may be away, and never after the grant is over
     */
    public String issue(UserGrant grant) {
        String token = SecretTokens.generate();
        OffsetDateTime expiresAt = OffsetDateTime.now(clock)
                .plus(grant.isOffline() ? properties.offlineIdleTimeout() : sessions.idleTimeout());
        repository.insert(SecretTokens.hash(token), grant.id(),
                expiresAt.isBefore(grant.expiresAt()) ? expiresAt : grant.expiresAt());
        return token;
    }
}
