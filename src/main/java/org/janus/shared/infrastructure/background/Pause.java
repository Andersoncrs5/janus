package org.janus.shared.infrastructure.background;

import io.quarkus.runtime.ShutdownEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Waits. Its own class, so that tests do not have to, and so that nothing waits when the application stops.
 */
@ApplicationScoped
public class Pause {

    private final CountDownLatch end = new CountDownLatch(1);

    void stop(@Observes ShutdownEvent event) {
        end.countDown();
    }

    public boolean isStopping() {
        return end.getCount() == 0;
    }

    /**
     * @throws IllegalStateException when the application stops meanwhile
     */
    public void last(Duration duration) {
        if (!passes(duration)) {
            throw new IllegalStateException("The application stops");
        }
    }

    /**
     * @return whether it lasted as long as it should. Otherwise the application stops
     */
    public boolean passes(Duration duration) {
        try {
            return !end.await(duration.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
