package org.janus.shared.infrastructure.health;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.oneOf;

@QuarkusTest
@Tag("integration")
@DisplayName("Who asks how Janus is")
class WellnessTest {

    private static final String DATABASE = "Database connections health check";

    @ConfigProperty(name = "quarkus.management.test-port")
    int port;

    private ValidatableResponse ask(String part) {
        return given().when().get("http://localhost:" + port + "/q/health" + part).then();
    }

    @Test
    @DisplayName("hears about each system around it, and what happens without it")
    void well() {
        ask("/well").statusCode(200)
                .body("status", equalTo("UP"))
                .body("checks.name", containsInAnyOrder("Redis", "Kafka", "Mail server"))
                .body("checks.data.state", everyItem(not(blankOrNullString())));
    }

    @Test
    @DisplayName("hears only about the database when it wants to know whether Janus can answer")
    void ready() {
        ask("/ready").statusCode(200).body("checks.name", hasItem(DATABASE))
                .body("checks.name", not(hasItem(oneOf("Redis", "Kafka", "Mail server"))));
    }

    @Test
    @DisplayName("hears nothing about others when it wants to know whether the process works")
    void live() {
        ask("/live").statusCode(200)
                .body("checks.name", not(hasItem(oneOf("Redis", "Kafka", "Mail server", DATABASE))));
    }
}
