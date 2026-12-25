package org.janus.modules.social.adapter.out.provider;

import org.janus.modules.social.domain.profile.ProviderException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Something that another system said, which nobody needs to ask for each time. When that system does not say it again,
 * what it said before is still good.
 */
final class Remembered<T> {

    /**
     * How long nobody asks again, also when somebody misses something in the answer.
     */
    private static final Duration BREAK = Duration.ofMinutes(1);

    private final Supplier<T> question;
    private final Duration lifetime;
    private final Clock clock;
    private final Lock lock = new ReentrantLock();

    private T value;
    private Instant askedAt = Instant.MIN;
    private Instant goodUntil = Instant.MIN;

    Remembered(Supplier<T> question, Duration lifetime, Clock clock) {
        this.question = question;
        this.lifetime = lifetime;
        this.clock = clock;
    }

    T get() {
        return latest(() -> goodUntil);
    }

    /**
     * For who misses something in the value.
     */
    T newer() {
        return latest(() -> value == null ? Instant.MIN : askedAt.plus(BREAK));
    }

    private T latest(Supplier<Instant> goodUntil) {
        lock.lock();
        try {
            Instant now = clock.instant();
            if (now.isBefore(goodUntil.get())) {
                return value;
            }
            ask(now);
            return value;
        } finally {
            lock.unlock();
        }
    }

    private void ask(Instant now) {
        try {
            value = question.get();
            goodUntil = now.plus(lifetime);
        } catch (ProviderException problem) {
            if (value == null) {
                throw problem;
            }
            goodUntil = now.plus(BREAK);
        }
        askedAt = now;
    }
}
