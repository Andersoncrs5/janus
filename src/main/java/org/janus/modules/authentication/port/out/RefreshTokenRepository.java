package org.janus.modules.authentication.port.out;

import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends GenericRepository<RefreshTokenEntity, UUID> {
    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

    /**
     * Finds a token that was not used, was not revoked and did not expire, and locks it: only one request gets it.
     */
    Optional<RefreshTokenEntity> findUsableForUpdate(String tokenHash, OffsetDateTime now);

    int revokeAllBySessionId(UUID sessionId);
    int revokeAllByUserId(UUID userId);

}
