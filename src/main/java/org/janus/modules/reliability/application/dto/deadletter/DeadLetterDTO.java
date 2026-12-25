package org.janus.modules.reliability.application.dto.deadletter;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.deadletter.DeadLetter;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * @param traceId finds the request that it comes from in the logs and in the traces
 * @param payload only when one letter is asked for, and its queue has no secrets
 */
public record DeadLetterDTO(
        UUID id,
        String queue,
        String type,
        String subject,
        String reason,
        OffsetDateTime createdAt,
        OffsetDateTime diedAt,
        String traceId,
        String payload
) {

    public static DeadLetterDTO of(DeadLetter letter) {
        return new DeadLetterDTO(letter.id(), letter.queue(), letter.type(), letter.subject(), letter.reason(),
                letter.createdAt(), letter.diedAt(), traceIdOf(letter.traceparent()), letter.payload());
    }

    public static DeadLetterDTO withoutPayload(DeadLetter letter) {
        return new DeadLetterDTO(letter.id(), letter.queue(), letter.type(), letter.subject(), letter.reason(),
                letter.createdAt(), letter.diedAt(), traceIdOf(letter.traceparent()), null);
    }

    private static @Nullable String traceIdOf(@Nullable String traceparent) {
        return traceparent == null ? null : traceparent.split("-")[1];
    }
}
