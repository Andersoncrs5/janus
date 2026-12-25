package org.janus.modules.oauth.domain.logout;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Something that Janus has to tell an application: a login of one of its users is over.
 *
 * @param attempts    how many times somebody tried to tell it
 * @param expiresAt   when it stops being of use
 * @param traceparent the request that it comes from, as in the W3C trace context
 */
@Builder(toBuilder = true)
public record LogoutNotice(
        UUID id,
        ApplicationLogin login,
        int attempts,
        OffsetDateTime createdAt,
        OffsetDateTime nextAttemptAt,
        OffsetDateTime expiresAt,
        @Nullable String traceparent
) {
}
