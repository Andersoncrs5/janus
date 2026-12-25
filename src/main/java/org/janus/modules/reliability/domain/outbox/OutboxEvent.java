package org.janus.modules.reliability.domain.outbox;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * What other systems are told.
 *
 * @param id          tells a repeated event from a new one
 * @param topic       where it goes
 * @param data        what the event says, in JSON. In a message for a user it is encrypted, and gone when nobody
 *                    needs it here anymore
 * @param traceparent the request that caused it, as in the W3C trace context
 */
@Builder(toBuilder = true)
public record OutboxEvent(
        UUID id,
        String topic,
        String type,
        String subject,
        @Nullable String data,
        OffsetDateTime occurredAt,
        @Nullable String traceparent
) {

    /**
     * An event is an object in JSON, and an encrypted message is a text.
     */
    public boolean isSealed() {
        return data != null && data.startsWith("\"");
    }

    public boolean isReadable() {
        return data != null && !isSealed();
    }
}
