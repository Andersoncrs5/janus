package org.janus.modules.activity.domain.request;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.shared.domain.filter.TextMatch;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Which requests somebody looks for. What is {@code null} does not matter.
 */
@Builder
public record RequestRecordFilter(
        @Nullable UUID actorId,
        @Nullable UUID credentialId,
        @Nullable UUID actingAs,
        @Nullable String method,
        @Nullable String path,
        @Nullable TextMatch pathMatch,
        @Nullable Integer status,
        @Nullable Integer minStatus,
        @Nullable Integer maxStatus,
        @Nullable Integer minDuration,
        @Nullable Integer maxDuration,
        @Nullable String ipAddress,
        @Nullable String traceId,
        @Nullable OffsetDateTime from,
        @Nullable OffsetDateTime to
) {

    public RequestRecordFilter {
        pathMatch = Objects.requireNonNullElse(pathMatch, TextMatch.EXACT);
    }
}
