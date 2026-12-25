package org.janus.shared.infrastructure.observability;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("Endpoints for operators")
class OperatorEndpointsTest extends BaseTest {

    @TestHTTPResource(value = "/", management = true)
    URI operators;

    @ParameterizedTest
    @ValueSource(strings = {"/q/metrics", "/q/health", "/q/health/ready", "/q/health/live"})
    @DisplayName("are not where everybody else is")
    void notPublic(String path) {
        given().get(path).then().statusCode(404);

        given().get(operators.resolve(path)).then().statusCode(200);
    }

    @Test
    @DisplayName("say how fast each endpoint answers, in steps that add up when there are many instances")
    void latency() {
        given().get("/login").then().statusCode(200);

        assertThat(metrics()).contains("http_server_requests_seconds_bucket{method=\"GET\",outcome=\"SUCCESS\","
                + "status=\"200\",uri=\"/login\",le=\"0.25\"");
    }

    @Test
    @DisplayName("do not repeat what a visitor writes into an address, which would take the place of the endpoints")
    void visitors() {
        given().urlEncodingEnabled(false).get("/written-by-a-visitor%5C").then().statusCode(400);
        given().urlEncodingEnabled(false).get("/written-by-a-visitor").then().statusCode(404);

        assertThat(metrics()).contains("http_server_requests_seconds_count").doesNotContain("written-by-a-visitor");
    }

    @Test
    @DisplayName("say how many connections to the database there are, and how many requests wait for one")
    void database() {
        assertThat(metrics()).contains("agroal_available_count", "agroal_awaiting_count");
    }

    @Test
    @DisplayName("give Prometheus the format where a slow request says which trace it has")
    void exemplars() {
        // What Prometheus 3 sends
        String accept = "application/openmetrics-text;version=1.0.0;escaping=allow-utf-8;q=0.6,"
                + "application/openmetrics-text;version=0.0.1;q=0.5,text/plain;version=1.0.0;escaping=allow-utf-8;q=0.4,"
                + "text/plain;version=0.0.4;q=0.3,*/*;q=0.2";
        given().get("/login").then().statusCode(200);

        Response answer = given().header("Accept", accept).get(operators.resolve("/q/metrics"));

        assertThat(answer.contentType()).startsWith("application/openmetrics-text; version=1.0.0");
        assertThat(answer.asString()).endsWith("# EOF\n")
                .containsPattern("http_server_requests_seconds_bucket\\{.*uri=\"/login\".*} [0-9.]+ # \\{.*trace_id=");
    }

    @Test
    @DisplayName("give everybody else the metrics as plain text")
    void plain() {
        assertThat(given().get(operators.resolve("/q/metrics")).contentType()).startsWith("text/plain");
        assertThat(given().header("Accept", "text/html,*/*;q=0.8").get(operators.resolve("/q/metrics")).contentType())
                .startsWith("text/plain");
    }

    private String metrics() {
        return given().get(operators.resolve("/q/metrics")).asString();
    }
}
