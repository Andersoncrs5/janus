package org.janus.shared.domain.retry;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * How long to wait before another attempt: each time twice as long as before, until it is long enough.
 */
public record DoublingDelay(Duration first, Duration longest) {

    private static final int MAX_DOUBLINGS = 20;

    /**
     * @param attempts how many there were until now, at least one
     */
    public Duration after(int attempts) {
        Duration delay = first.multipliedBy(1L << Math.min(attempts - 1, MAX_DOUBLINGS));
        return delay.compareTo(longest) > 0 ? longest : delay;
    }

    /**
     * The same, plus up to a fifth by chance. What failed together would otherwise come back together.
     */
    public Duration spreadAfter(int attempts) {
        Duration delay = after(attempts);
        return delay.plusMillis(ThreadLocalRandom.current().nextLong(delay.toMillis() / 5 + 1));
    }
}
