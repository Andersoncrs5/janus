package org.janus.modules.reliability.domain.inbox;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A command that came, and what became of it. Janus remembers it so that it does nothing twice.
 *
 * @param senderId    the application, {@code null} when nobody knows who sent it
 * @param messageId   the one that the application gave it
 * @param source      what the application calls itself
 * @param resultId    what the command was done to
 * @param code        why it was refused, for programs
 * @param reason      why it was refused, for people
 * @param traceparent the request that it comes from, as in the W3C trace context
 * @param waits       how often it had to wait for another attempt
 * @param nextAttemptAt when Janus tries again, for one that waits
 * @param keyHash     of what has to stay in order, for one that waits. The key may be an e-mail
 * @param contentHash of all that came, for one that waits
 */
@Builder(toBuilder = true)
public record InboxMessage(
        UUID id,
        @Nullable UUID senderId,
        String messageId,
        String source,
        String type,
        InboxStatus status,
        @Nullable UUID resultId,
        @Nullable String code,
        @Nullable String reason,
        OffsetDateTime receivedAt,
        @Nullable String traceparent,
        int waits,
        @Nullable OffsetDateTime nextAttemptAt,
        @Nullable String keyHash,
        @Nullable String contentHash
) {
}
