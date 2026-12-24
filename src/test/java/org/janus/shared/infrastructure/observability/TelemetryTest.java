package org.janus.shared.infrastructure.observability;

import io.opentelemetry.api.OpenTelemetry;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("Telemetry")
class TelemetryTest {

    @Inject
    OpenTelemetry openTelemetry;

    @Test
    @DisplayName("has no reader of metrics, which Prometheus gets, because it makes the application wait 5 seconds to stop")
    void noMetricReaders() {
        assertThat(openTelemetry).asString().contains("SdkMeterProvider", "metricReaders=[]");
    }
}
