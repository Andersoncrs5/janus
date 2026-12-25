package org.janus.shared.domain.deadletter;

import jakarta.annotation.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Something that could not be delivered, and that nobody tries to deliver anymore until an operator says so.
 *
 * @param id          the one that it had in its queue
 * @param queue       where it waited
 * @param type        what kind of thing it is, such as the type of an event
 * @param subject     who or what it is about
 * @param payload     what its queue needs to try again
 * @param reason      why it was given up
 * @param createdAt   when it started to wait
 * @param traceparent the request that caused it, as in the W3C trace context
 */
public record DeadLetter(
        UUID id,
        String queue,
        String type,
        @Nullable String subject,
        String payload,
        String reason,
        OffsetDateTime createdAt,
        OffsetDateTime diedAt,
        @Nullable String traceparent
) {
}
