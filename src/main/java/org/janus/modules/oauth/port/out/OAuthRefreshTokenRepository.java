package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.domain.login.OAuthRefreshToken;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * The refresh tokens of the applications, by their hash. The ones of the sessions are somewhere else.
 */
public interface OAuthRefreshTokenRepository {

    void insert(String tokenHash, UUID grantId, OffsetDateTime expiresAt);

    Optional<OAuthRefreshToken> find(String tokenHash);

    /**
     * Finds a token, and makes who comes with the same one wait until this transaction ends.
     */
    Optional<OAuthRefreshToken> findForUpdate(String tokenHash);

    /**
     * Records the first use. The others change nothing.
     */
    void use(String tokenHash, OffsetDateTime now);
}
