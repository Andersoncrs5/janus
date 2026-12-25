package org.janus.modules.audit.domain.record;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Which records somebody looks for. What is {@code null} does not matter.
 *
 * @param event     the whole name, or how it starts and then a {@code *}, such as {@code user.*}
 * @param involving a user who did it, or whom it is about
 */
@Builder(toBuilder = true)
public record AuditFilter(
        @Nullable String event,
        @Nullable Outcome outcome,
        @Nullable UUID actorId,
        @Nullable UUID actingAs,
        @Nullable String subject,
        @Nullable UUID involving,
        @Nullable String ipAddress,
        @Nullable OffsetDateTime from,
        @Nullable OffsetDateTime to
) {
}
