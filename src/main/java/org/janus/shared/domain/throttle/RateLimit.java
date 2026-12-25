package org.janus.shared.domain.throttle;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Lets through so many attempts in a while, whoever makes them. It suits what many people do from the same place.
 */
public record RateLimit(int limit, Duration window) implements ThrottlePolicy {

    @Override
    public ThrottleState next(ThrottleState state, OffsetDateTime now) {
        int attempt = state.nextAttempt(now);
        OffsetDateTime end = attempt == 1 ? now.plus(window) : state.forgetAt();
        return new ThrottleState(attempt, attempt < limit ? ThrottleState.NOT_BLOCKED : end, end);
    }
}
