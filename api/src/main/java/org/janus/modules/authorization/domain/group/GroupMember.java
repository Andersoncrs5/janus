package org.janus.modules.authorization.domain.group;

import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * @param addedById {@code null} when no operator did it, or when the operator is gone
 */
public record GroupMember(UUID groupId, UUID userId, @Nullable UUID addedById, OffsetDateTime createdAt) {
}
