package org.janus.shared.domain.throttle;

import java.time.OffsetDateTime;

/**
 * @param attempts     how many there were
 * @param blockedUntil when there may be another
 * @param forgetAt     when they do not count anymore
 */
public record ThrottleState(int attempts, OffsetDateTime blockedUntil, OffsetDateTime forgetAt) {

    /**
     * @return the number of the next attempt
     */
    int nextAttempt(OffsetDateTime now) {
        return forgetAt.isAfter(now) ? attempts + 1 : 1;
    }
}
