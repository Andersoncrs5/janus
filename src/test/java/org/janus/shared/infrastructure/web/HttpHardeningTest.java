package org.janus.shared.infrastructure.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@DisplayName("Every answer")
class HttpHardeningTest extends BaseTest {

    private static final String FRONT_END = "http://localhost:3000";

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "PATCH", "DELETE"})
    @DisplayName("lets the front end use every method of the API, without cookies")
    void preflight(String method) {
        given().header("Origin", FRONT_END)
                .header("Access-Control-Request-Method", method)
                .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key")
                .when().options("/v1/user")
                .then().statusCode(200)
                .header("Access-Control-Allow-Origin", FRONT_END)
                .header("Access-Control-Allow-Methods", containsString(method))
                .header("Access-Control-Allow-Headers", containsString("idempotency-key"))
                .header("Access-Control-Allow-Credentials", "false")
                .header("Access-Control-Max-Age", "3600");
    }

    @Test
    @DisplayName("lets the front end read when to try again")
    void exposedHeaders() {
        given().header("Origin", FRONT_END)
                .when().get("/v1/user/me")
                .then().statusCode(401)
                .header("Access-Control-Allow-Origin", FRONT_END)
                .header("Access-Control-Expose-Headers", allOf(
                        containsString("Retry-After"), containsString("WWW-Authenticate")))
                .header("Vary", containsStringIgnoringCase("origin"));
    }

    @Test
    @DisplayName("is not for the pages of other sites")
    void otherOrigins() {
        given().header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "GET")
                .when().options("/v1/user")
                .then().statusCode(403).header("Access-Control-Allow-Origin", nullValue());
        given().header("Origin", "https://evil.example")
                .when().get("/v1/user/me")
                .then().statusCode(403).header("Access-Control-Allow-Origin", nullValue());
    }
}
