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

    public boolean isAllowed() {
        return retryIn.isZero();
    }
}
