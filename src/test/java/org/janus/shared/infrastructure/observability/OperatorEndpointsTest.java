package org.janus.shared.infrastructure.observability;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;

import static io.restassured.RestAssured.given;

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
}
