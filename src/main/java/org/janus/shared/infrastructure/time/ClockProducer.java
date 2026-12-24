package org.janus.shared.infrastructure.time;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;

/**
 * Everything that depends on the time asks this clock, so that tests can move it.
 */
@ApplicationScoped
public class ClockProducer {

    /**
     * PostgreSQL keeps microseconds. With more than that, a time read from the database could be after the one written.
     */
    @Produces
    @Singleton
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.of(1, ChronoUnit.MICROS));
    }
}
