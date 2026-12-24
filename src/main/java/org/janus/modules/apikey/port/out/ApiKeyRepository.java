package org.janus.modules.apikey.port.out;

import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface ApiKeyRepository extends GenericRepository<ApiKeyEntity, UUID> {

    /**
     * @return the keys that nobody revoked, also the ones that expired, the newest first
     */
    List<ApiKeyEntity> findByUserId(UUID userId);

    /**
     * @return how many keys of the user still work
     */
    long countActive(UUID userId, OffsetDateTime now);
}
