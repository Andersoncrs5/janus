package org.janus.modules.apikey.port.out;

import jakarta.annotation.Nullable;
import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.page.Page;

import java.time.Duration;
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
     * Marks the keys that stop working soon, so nobody hears about them twice. The ones that were made for less time than
     * that do not count: their owners just chose it.
     *
     * @param ahead how long before a key expires is soon
     * @return the keys that it marked
     */
    List<ApiKeyEntity> markExpiring(OffsetDateTime now, Duration ahead);

    /**
     * @return how many keys of the user still work
     */
    long countActive(UUID userId, OffsetDateTime now);
}
