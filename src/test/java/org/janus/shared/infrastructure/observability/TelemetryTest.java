package org.janus.shared.infrastructure.observability;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.support.BaseTest;
import org.janus.support.RecordedSpans;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.opentelemetry.api.common.AttributeKey.stringKey;
import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Telemetry")
class TelemetryTest extends BaseTest {

    @Inject
    OpenTelemetry openTelemetry;

    @Inject
    RecordedSpans spans;

    @Test
    @DisplayName("has no reader of metrics, which makes the application wait 5 seconds to stop")
    void noMetricReaders() {
        assertThat(openTelemetry).asString().contains("SdkMeterProvider", "metricReaders=[]");
    }

    @Test
    @DisplayName("goes nowhere when nobody says where a collector is")
    void noCollector() {
        assertThat(openTelemetry).asString().contains("NoopSpanExporter", "NoopLogRecordExporter")
                .doesNotContain("localhost:4317");
    }

    @Test
    @DisplayName("shows what a request asked the database, without the values")
    void queriesInTraces() {
        String email = anyAddress();
        request().header("X-Forwarded-For", "192.0.2.77")
                .body(new LoginUserDTO(email, PASSWORD)).post("/v1/auth/login").then().statusCode(401);

        SpanData query = spans.find(span -> String.valueOf(span.getAttributes().get(stringKey("db.statement")))
                .startsWith("SELECT * FROM users"));

        assertThat(query.getParentSpanContext().isValid()).isTrue();
        assertThat(query).asString().contains("?").doesNotContain(email);
    }

    @Test
    @DisplayName("tells no collector the secrets that come in the address of a page")
    void noSecretsInTraces() {
        String browser = "browser-" + UUID.randomUUID();
        given().header("User-Agent", browser).get("/reset-password?token=the-secret-of-a-link").then().statusCode(200);

        assertThat(spans.find(span -> browser.equals(span.getAttributes().get(stringKey("user_agent.original")))))
                .asString().contains("token=REDACTED").doesNotContain("the-secret-of-a-link");
    }
}
