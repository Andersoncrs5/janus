package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import lombok.With;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * @param members {@code null} when nobody asked who they are
 */
public record ProvisionedGroup(
        UUID id,
        String name,
        @Nullable String externalId,
        @With @Nullable Set<UUID> members,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
