package org.janus.shared.infrastructure.observability;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.semconv.UrlAttributes;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.support.RecordedSpans;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("Telemetry")
class TelemetryTest {

    @Inject
    OpenTelemetry openTelemetry;

    @Inject
    RecordedSpans spans;

    @Test
    @DisplayName("has no reader of metrics, which Prometheus gets, because it makes the application wait 5 seconds to stop")
    void noMetricReaders() {
        assertThat(openTelemetry).asString().contains("SdkMeterProvider", "metricReaders=[]");
    }

    @Test
    @DisplayName("tells no collector the secrets that come in the address of a page")
    void noSecretsInTraces() {
        given().get("/reset-password?token=the-secret-of-a-link").then().statusCode(200);

        assertThat(spans.find(span -> "/reset-password".equals(span.getAttributes().get(UrlAttributes.URL_PATH))))
                .asString().contains("token=REDACTED").doesNotContain("the-secret-of-a-link");
    }
}
