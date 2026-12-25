package org.janus.modules.activity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.awaitility.Awaitility;
import org.janus.modules.activity.port.in.request.ISaveRequestsUseCase;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("The log of the requests")
class RequestLogControllerTest extends BaseTest {

    @Inject
    ISaveRequestsUseCase saveRequests;

    private TokenResponse operator;

    @BeforeEach
    void operator() {
        operator = createOperatorHTTP("request-log:read", "roles:read");
    }

    private ValidatableResponse find(Map<String, ?> filter) {
        return as(operator).queryParams(filter).when().get("/v1/request-log").then().statusCode(200);
    }

    /**
     * Waits for it, because Janus writes a request down after it answered.
     */
    private JsonPath only(Map<String, ?> filter) {
        return Awaitility.await().atMost(Duration.ofSeconds(5)).until(() -> {
            saveRequests.execute();
            return find(filter).extract().jsonPath();
        }, answer -> answer.getList("content").size() == 1);
    }

    @Test
    @DisplayName("says who asked for what, from where, and what became of it")
    void tells() {
        UUID role = initRole().getId();
        String address = anyAddress();

        as(operator).header("X-Forwarded-For", address).header("User-Agent", "Firefox")
                .when().get("/v1/role/" + role + "?secret=1").then().statusCode(200);

        JsonPath found = only(Map.of("ipAddress", address));
        assertThat(found.getMap("content[0]"))
                .containsEntry("method", "GET")
                .containsEntry("route", "/v1/role/{id}")
                .containsEntry("path", "/v1/role/" + role)
                .containsEntry("status", 200)
                .containsEntry("actorType", "USER")
                .containsEntry("actorId", operator.user().getId().toString())
                .containsEntry("userAgent", "Firefox")
                .hasEntrySatisfying("traceId", trace -> assertThat((String) trace).matches("[0-9a-f]{32}"))
                .hasEntrySatisfying("durationMillis", time -> assertThat((int) time).isNotNegative())
                .hasEntrySatisfying("credentialId", session -> assertThat(session).isNotNull());
    }

    @Test
    @DisplayName("has what nobody was allowed to do, and what does not exist")
    void refused() {
        String address = anyAddress();
        given().header("X-Forwarded-For", address).when().get("/v1/role").then().statusCode(401);

        assertThat(only(Map.of("ipAddress", address, "status", 401)).getMap("content[0]"))
                .containsEntry("route", "/v1/role")
                .containsEntry("actorType", "ANONYMOUS")
                .containsEntry("actorId", null);

        given().header("X-Forwarded-For", address).when().get("/v1/no/such/thing").then().statusCode(404);

        assertThat(only(Map.of("ipAddress", address, "status", "404")).getMap("content[0]"))
                .containsEntry("route", null)
                .containsEntry("path", "/v1/no/such/thing");
        assertThat(only(Map.of("ipAddress", address, "path", "/v1/no/", "path_match", "STARTS_WITH")).getList("content"))
                .hasSize(1);
    }

    @Test
    @DisplayName("has the pages, but not what machines ask for all day")
    void pages() {
        String address = anyAddress();
        given().header("X-Forwarded-For", address).when().get("/.well-known/jwks.json").then().statusCode(200);
        given().header("X-Forwarded-For", address).when().get("/login").then().statusCode(200);

        assertThat(only(Map.of("ipAddress", address)).getString("content[0].route")).isEqualTo("/login");
    }

    @Test
    @DisplayName("finds one request by the trace that an answer names")
    void byTrace() {
        String trace = as(createUserHTTP()).when().get("/v1/role").then().statusCode(403).extract().path("traceId");

        assertThat(only(Map.of("traceId", trace)).getMap("content[0]"))
                .containsEntry("status", 403).containsEntry("actorType", "USER");
    }

    @Test
    @DisplayName("is not for everybody")
    void permission() {
        as(createUserHTTP()).when().get("/v1/request-log").then().statusCode(403);
    }

    @ParameterizedTest
    @CsvSource({"status, 6xx", "status, 20", "size, 101", "from, yesterday", "actorId, ana"})
    @DisplayName("says when nobody can understand what somebody looks for")
    void wrongFilter(String name, String value) {
        as(operator).queryParam(name, value).when().get("/v1/request-log").then().statusCode(400);
    }

    @Test
    @DisplayName("gives some at a time")
    void slices() {
        String address = anyAddress();
        for (int i = 0; i < 3; i++) {
            given().header("X-Forwarded-For", address).when().get("/v1/role").then().statusCode(401);
        }
        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            saveRequests.execute();
            find(Map.of("ipAddress", address)).body("content", hasSize(3)).body("next", nullValue());
        });

        Integer next = find(Map.of("ipAddress", address, "size", 2)).body("content", hasSize(2)).extract().path("next");
        find(Map.of("ipAddress", address, "size", 2, "before", next)).body("content", hasSize(1));
    }
}
