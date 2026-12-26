package org.janus.modules.notification.domain.email;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * An e-mail that waits to be sent.
 *
 * @param content     the e-mail, encrypted
 * @param attempts    how many times somebody tried to send it
 * @param expiresAt   when it stops being of use
 * @param traceparent the request that it comes from, as in the W3C trace context
 */
@Builder(toBuilder = true)
public record QueuedEmail(
        UUID id,
        String content,
        int attempts,
        OffsetDateTime createdAt,
        OffsetDateTime nextAttemptAt,
        OffsetDateTime expiresAt,
        @Nullable String traceparent
) {
}
