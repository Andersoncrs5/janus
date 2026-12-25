package org.janus.shared.infrastructure.observability;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.Locale;

/**
 * Counts what became of the things that wait to be delivered to others.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class DeliveryMetrics {

    public enum Outcome {

        DELIVERED,

        /** The other side does not want it. */
        REFUSED,

        /** It did not work now, and Janus tries again later. */
        POSTPONED,

        /** It did not work for too long. */
        GIVEN_UP
    }

    private final MeterRegistry meters;

    public void count(String queue, Outcome outcome) {
        count(queue, outcome, 1);
    }

    public void count(String queue, Outcome outcome, int howMany) {
        String name = outcome.name().toLowerCase(Locale.ROOT).replace('_', '-');
        meters.counter("janus.deliveries", "queue", queue, "outcome", name).increment(howMany);
    }
}
