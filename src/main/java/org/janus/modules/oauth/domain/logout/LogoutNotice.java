package org.janus.modules.oauth.domain.logout;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Something that Janus has to tell an application: a login of one of its users is over.
 *
 * @param attempts  how many times somebody tried to tell it
 * @param expiresAt when it stops being of use
 */
public record LogoutNotice(
        UUID id,
        ApplicationLogin login,
        int attempts,
        OffsetDateTime nextAttemptAt,
        OffsetDateTime expiresAt) {
}
