package org.janus.modules.notification.domain.email;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * An e-mail that waits to be sent.
 *
 * @param content   the e-mail, encrypted
 * @param attempts  how many times somebody tried to send it
 * @param expiresAt when it stops being of use
 */
public record QueuedEmail(
        UUID id,
        String content,
        int attempts,
        OffsetDateTime nextAttemptAt,
        OffsetDateTime expiresAt) {
}
