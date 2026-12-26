package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientSecretRepository extends GenericRepository<ClientSecretEntity, UUID> {

    /**
     * @return the secrets that nobody took away, also the ones that expired, the newest first
     */
    List<ClientSecretEntity> findByClient(UUID clientId);

    /**
     * @param hash of the text that somebody says is a secret
     */
    Optional<ClientSecretEntity> findActive(String hash, OffsetDateTime now);

    boolean isActive(UUID id, OffsetDateTime now);

    void recordUse(UUID id, OffsetDateTime at);

    /**
     * @return how many secrets of the application still work
     */
    long countActive(UUID clientId, OffsetDateTime now);
}
