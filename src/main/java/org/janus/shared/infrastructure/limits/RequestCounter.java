package org.janus.shared.infrastructure.limits;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.throttle.RateLimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Counts requests in memory, which costs next to nothing. The requests of a limit come back little by little, one share
 * of the window at a time, so nobody can send twice as many around the end of a window.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RequestCounter {

    private static final long SWEEP_EVERY = Duration.ofMinutes(1).toNanos();

    /**
     * When each one has all of its requests again. Who is not here has them already.
     */
    private final ConcurrentMap<String, Long> fullAgain = new ConcurrentHashMap<>();
    private final AtomicLong nextSweep = new AtomicLong();
    private final Clock clock;

    /**
     * @param name of the limit
     * @param who  has it
     */
    public RequestUsage count(String name, String who, RateLimit limit) {
        long now = now();
        forgetOthers(now);
        long window = limit.window().toNanos();
        long share = window / limit.limit();
        AtomicLong wait = new AtomicLong();
        long full = fullAgain.compute(name + ":" + who, (_, before) -> {
            long start = before == null ? now : Math.max(before, now);
            wait.set(Math.max(start + share - now - window, 0));
            return wait.get() > 0 ? start : start + share;
        });
        return new RequestUsage(name, limit, (int) ((window - (full - now)) / share),
                Duration.ofNanos(full - now), Duration.ofNanos(wait.get()));
    }

    private void forgetOthers(long now) {
        long next = nextSweep.get();
        if (now >= next && nextSweep.compareAndSet(next, now + SWEEP_EVERY)) {
            fullAgain.values().removeIf(full -> full <= now);
        }
    }

    private long now() {
        Instant now = clock.instant();
        return TimeUnit.SECONDS.toNanos(now.getEpochSecond()) + now.getNano();
    }

    int size() {
        return fullAgain.size();
    }
}
