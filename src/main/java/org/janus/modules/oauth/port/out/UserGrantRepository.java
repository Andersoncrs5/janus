package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.domain.login.UserGrant;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserGrantRepository {

    void insert(UserGrant grant);

    /**
     * Finds a grant that nobody revoked and that did not expire. The session that it needs may be over.
     */
    Optional<UserGrant> findActive(UUID id, OffsetDateTime now);

    /**
     * Finds the grants of a user that {@link #findActive} finds.
     */
    List<UserGrant> findActiveByUserId(UUID userId, OffsetDateTime now);

    /**
     * Finds the grants of a session that {@link #findActive} finds.
     */
    List<UserGrant> findActiveBySessionId(UUID sessionId, OffsetDateTime now);

    void use(UUID id, OffsetDateTime now);

    /**
     * @return what ended, if it was good until now
     */
    Optional<UserGrant> revoke(UUID id);

    /**
     * Ends the grants of a session that do not go on without it.
     */
    void revokeBoundTo(UUID sessionId);

    /**
     * @return what ended
     */
    List<UserGrant> revokeAllByUserId(UUID userId);

    /**
     * @return what ended
     */
    List<UserGrant> revokeAllByUserIdAndClientId(UUID userId, UUID clientId);
}
