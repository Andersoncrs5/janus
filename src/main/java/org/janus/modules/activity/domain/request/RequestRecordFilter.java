package org.janus.modules.activity.domain.request;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Which requests somebody looks for. What is {@code null} does not matter.
 *
 * @param path the whole path, or how it starts and then a {@code *}, such as {@code /v1/role/*}
 */
@Builder
public record RequestRecordFilter(
        @Nullable UUID actorId,
        @Nullable UUID credentialId,
        @Nullable UUID actingAs,
        @Nullable String method,
        @Nullable String path,
        @Nullable Integer minStatus,
        @Nullable Integer maxStatus,
        @Nullable String ipAddress,
        @Nullable String traceId,
        @Nullable OffsetDateTime from,
        @Nullable OffsetDateTime to
) {
}
