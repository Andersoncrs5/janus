package org.janus.shared.domain.throttle;

import java.time.OffsetDateTime;

/**
 * @param attempts     how many there were
 * @param blockedUntil when there may be another, or {@link #NOT_BLOCKED}
 * @param forgetAt     when they do not count anymore
 */
public record ThrottleState(int attempts, OffsetDateTime blockedUntil, OffsetDateTime forgetAt) {

    /**
     * There may be another right now. It is not the current time, because the clock of another instance, or of another
     * request that waited for this one, may be a little behind.
     */
    public static final OffsetDateTime NOT_BLOCKED = OffsetDateTime.MIN;

    /**
     * @return the number of the next attempt
     */
    int nextAttempt(OffsetDateTime now) {
        return forgetAt.isAfter(now) ? attempts + 1 : 1;
    }
}
