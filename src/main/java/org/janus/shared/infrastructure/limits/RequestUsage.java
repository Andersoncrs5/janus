package org.janus.shared.infrastructure.limits;

import org.janus.shared.domain.throttle.RateLimit;

import java.time.Duration;

/**
 * What is left of a limit after a request.
 *
 * @param name      of the limit
 * @param untilFull how long until all requests of the limit are there again, if no other comes
 * @param retryIn   how long until the next one gets through, {@link Duration#ZERO} when this one did
 */
public record RequestUsage(String name, RateLimit limit, int remaining, Duration untilFull, Duration retryIn) {

    static RequestUsage of(String name, RateLimit limit, Duration untilFull, Duration retryIn) {
        long share = limit.window().dividedBy(limit.limit()).toNanos();
        long remaining = limit.window().minus(untilFull).toNanos() / share;
        return new RequestUsage(name, limit, (int) remaining, untilFull, retryIn);
    }

    public boolean isAllowed() {
        return retryIn.isZero();
    }
}
