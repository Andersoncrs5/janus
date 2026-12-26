package org.janus.shared.infrastructure.resilience;

import org.janus.shared.domain.exception.UnavailableException;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Lets only so many do something at the same time. The others wait for a while, and then have to come back later. That
 * way many who come together do not take everything that all others need.
 */
public class Bulkhead {

    private final Semaphore places;
    private final Duration patience;

    /**
     * @param places   how many there are at the same time
     * @param patience how long the others wait
     */
    public Bulkhead(int places, Duration patience) {
        this.places = new Semaphore(places, true);
        this.patience = patience;
    }

    /**
     * @throws UnavailableException when there was no place in all this time
     */
    public <T> T run(Supplier<T> work) {
        if (!isIn()) {
            throw new UnavailableException("There is too much to do", null);
        }
        try {
            return work.get();
        } finally {
            places.release();
        }
    }

    private boolean isIn() {
        try {
            return places.tryAcquire(patience.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
