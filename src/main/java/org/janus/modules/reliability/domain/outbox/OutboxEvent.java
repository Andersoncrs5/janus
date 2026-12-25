package org.janus.modules.reliability.domain.outbox;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * An event that waits to be published.
 *
 * @param id          tells a repeated event from a new one
 * @param topic       where it goes
 * @param data        what the event says, in JSON. It is encrypted when the event is only for some
 * @param traceparent the request that caused it, as in the W3C trace context
 */
@Builder(toBuilder = true)
public record OutboxEvent(
        UUID id,
        String topic,
        String type,
        String subject,
        String data,
        OffsetDateTime occurredAt,
        @Nullable String traceparent
) {
}
