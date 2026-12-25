package org.janus.modules.audit.domain.record;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.shared.domain.filter.TextMatch;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Which records somebody looks for. What is {@code null} does not matter.
 *
 * @param involving a user who did it, or whom it is about
 */
@Builder(toBuilder = true)
public record AuditFilter(
        @Nullable String event,
        @Nullable TextMatch eventMatch,
        @Nullable Outcome outcome,
        @Nullable UUID actorId,
        @Nullable UUID actingAs,
        @Nullable String subject,
        @Nullable TextMatch subjectMatch,
        @Nullable UUID involving,
        @Nullable String ipAddress,
        @Nullable String traceId,
        @Nullable OffsetDateTime from,
        @Nullable OffsetDateTime to
) {

    public AuditFilter {
        eventMatch = Objects.requireNonNullElse(eventMatch, TextMatch.EXACT);
        subjectMatch = Objects.requireNonNullElse(subjectMatch, TextMatch.EXACT);
    }
}
