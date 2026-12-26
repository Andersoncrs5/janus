package org.janus.modules.authorization.application.dto.group;

import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

public record GroupMemberDTO(UUID userId, @Nullable UUID addedById, OffsetDateTime createdAt) {
}
