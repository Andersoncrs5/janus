package org.janus.modules.apikey.port.out;

import jakarta.annotation.Nullable;
import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApiKeyRepository extends GenericRepository<ApiKeyEntity, UUID> {

    Page<ApiKeyEntity> findAll(ApiKeyFilterDTO filter);

    /**
     * @return the keys that nobody revoked, also the ones that expired, the newest first
     */
    List<ApiKeyEntity> findByUserId(UUID userId);

    /**
     * @return the key with this hash, unless it expired or somebody revoked it
     */
    Optional<ApiKeyEntity> findActive(String hash, OffsetDateTime now);

    /**
     * @param address where the request came from
     */
    void recordUse(UUID id, OffsetDateTime at, @Nullable String address);

    /**
     * @return how many keys of the user still work
     */
    long countActive(UUID userId, OffsetDateTime now);
}
