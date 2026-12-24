package org.janus.modules.oauth.domain.login;

import jakarta.annotation.Nullable;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * What an application changes for new tokens when the user is not there.
 *
 * @param usedAt when the application got another one for it
 */
public record OAuthRefreshToken(UUID grantId, @Nullable OffsetDateTime usedAt, OffsetDateTime expiresAt) {

    public boolean works(OffsetDateTime now) {
        return usedAt == null && expiresAt.isAfter(now);
    }

    /**
     * The application throws a token away as soon as it has the next one, so only somebody else would show it later.
     *
     * @param leeway for how long the application may not have got the answer, and tries again
     */
    public boolean cameBack(OffsetDateTime now, Duration leeway) {
        return usedAt != null && usedAt.plus(leeway).isBefore(now);
    }
}
