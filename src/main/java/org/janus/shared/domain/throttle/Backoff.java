package org.janus.shared.domain.throttle;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Makes each attempt wait twice as long as the one before. It suits what a person gets wrong now and then, like a
 * password: a few mistakes cost nothing, and guessing never pays off.
 *
 * @param freeAttempts how many attempts there are before the first wait
 * @param firstDelay   how long the first wait is
 * @param maxDelay     how long the longest wait is
 * @param forgetAfter  how long after the last attempt everything starts again
 */
public record Backoff(int freeAttempts, Duration firstDelay, Duration maxDelay, Duration forgetAfter)
        implements ThrottlePolicy {

    private static final int MAX_DOUBLINGS = 20;

    @Override
    public ThrottleState next(ThrottleState state, OffsetDateTime now) {
        int attempt = state.nextAttempt(now);
        return new ThrottleState(attempt, now.plus(delayAfter(attempt)), now.plus(forgetAfter));
    }

    private Duration delayAfter(int attempt) {
        if (attempt < freeAttempts) {
            return Duration.ZERO;
        }
        Duration delay = firstDelay.multipliedBy(1L << Math.min(attempt - freeAttempts, MAX_DOUBLINGS));
        return delay.compareTo(maxDelay) > 0 ? maxDelay : delay;
    }
}
