package org.janus.modules.authorization.application.dto.group;

import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * A group as other systems hear about it.
 */
public record GroupStateDTO(
        UUID id,
        Long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        @Nullable OffsetDateTime deletedAt,
        String name,
        @Nullable String description,
        Boolean isProvisioned,
        @Nullable String externalId,
        List<RoleOfGroupDTO> roles
) {
}
