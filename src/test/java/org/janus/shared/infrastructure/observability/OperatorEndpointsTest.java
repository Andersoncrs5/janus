package org.janus.shared.infrastructure.observability;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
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
                + "status=\"200\",uri=\"/login\",le=\"0.25\"}");
    }

    @Test
    @DisplayName("say how many connections to the database there are, and how many requests wait for one")
    void database() {
        assertThat(metrics()).contains("agroal_available_count", "agroal_awaiting_count");
    }

    private String metrics() {
        return given().get(operators.resolve("/q/metrics")).asString();
    }
}
