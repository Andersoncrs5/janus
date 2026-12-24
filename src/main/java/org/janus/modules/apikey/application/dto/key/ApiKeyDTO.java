package org.janus.modules.apikey.application.dto.key;

import org.janus.modules.apikey.domain.entity.ApiKeyEntity;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * @param start        how the key starts. Nobody can show the rest again
 * @param networks     addresses and networks from which it works. Everywhere, when there are none
 * @param lastUsedFrom the address of the last request
 * @param revokedAt    {@code null} while nobody revoked it
 */
public record ApiKeyDTO(
        UUID id,
        UUID userId,
        String name,
        String start,
        Set<String> permissions,
        Set<String> networks,
        OffsetDateTime createdAt,
        OffsetDateTime expiresAt,
        OffsetDateTime lastUsedAt,
        String lastUsedFrom,
        OffsetDateTime revokedAt
) {

    public static ApiKeyDTO of(ApiKeyEntity key) {
        return new ApiKeyDTO(
                key.getId(),
                key.getUserId(),
                key.getName(),
                key.getStart(),
                new TreeSet<>(key.getPermissions()),
                new TreeSet<>(key.getNetworks()),
                key.getCreatedAt(),
                key.getExpiresAt(),
                key.getLastUsedAt(),
                key.getLastUsedFrom(),
                key.getDeletedAt());
    }
}
