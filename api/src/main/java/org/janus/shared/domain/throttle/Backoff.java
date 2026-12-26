package org.janus.shared.domain.throttle;

import org.janus.shared.domain.retry.DoublingDelay;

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

    @Override
    public ThrottleState next(ThrottleState state, OffsetDateTime now) {
        int attempt = state.nextAttempt(now);
        return new ThrottleState(attempt, blockedUntil(attempt, now), now.plus(forgetAfter));
    }

    private OffsetDateTime blockedUntil(int attempt, OffsetDateTime now) {
        return attempt < freeAttempts
                ? ThrottleState.NOT_BLOCKED
                : now.plus(new DoublingDelay(firstDelay, maxDelay).after(attempt - freeAttempts + 1));
    }
}
