package org.janus.shared.infrastructure.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Metrics of deliveries")
class DeliveryMetricsTest {

    private final MeterRegistry meters = new SimpleMeterRegistry();
    private final DeliveryMetrics deliveries = new DeliveryMetrics(meters);

    @Test
    @DisplayName("count each queue and each outcome on its own")
    void counts() {
        deliveries.count("emails", Outcome.DELIVERED);
        deliveries.count("events", Outcome.DELIVERED, 40);
        deliveries.count("events", Outcome.DELIVERED, 2);
        deliveries.count("events", Outcome.GIVEN_UP);

        assertThat(count("emails", "delivered")).isEqualTo(1);
        assertThat(count("events", "delivered")).isEqualTo(42);
        assertThat(count("events", "given-up")).isEqualTo(1);
    }

    private double count(String queue, String outcome) {
        return meters.get("janus.deliveries").tags("queue", queue, "outcome", outcome).counter().count();
    }
}
