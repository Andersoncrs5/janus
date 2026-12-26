package org.janus.modules.retention.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/retention")
class RetentionControllerTest extends BaseTest {

    private static final String RETENTION = "/v1/retention";

    private TokenResponse operator;

    @BeforeEach
    void setUp() {
        operator = createOperatorHTTP("retention:read", "retention:update");
    }

    @AfterEach
    void tearDown() {
        as(operator).delete(RETENTION + "/job-runs").then().statusCode(200);
        as(operator).delete(RETENTION + "/request-log").then().statusCode(200);
    }

    @Test
    @DisplayName("shows how long each history stays, with the settings as the start")
    void findAll() {
        as(operator).get(RETENTION).then().statusCode(200)
                .body("data.history", contains("access-records", "audit-log", "request-log", "job-runs", "inbox",
                        "outbox", "dead-letters"))
                .body("data.keepForDays", contains(185, 730, 185, 90, 30, 30, 90))
                .body("data.minimumDays", contains(184, 184, 184, 1, 1, 1, 1));
        as(operator).get(RETENTION + "/audit-log").then().statusCode(200)
                .body("data.deletesOld", equalTo(true))
                .body("data.isCustomized", equalTo(false));
    }

    @Test
    @DisplayName("changes how long a history stays, writes down who did it, and goes back to the settings")
    void changes() {
        as(operator).body(Map.of("deletesOld", false, "keepForDays", 400)).put(RETENTION + "/job-runs").then()
                .statusCode(200)
                .body("data.deletesOld", equalTo(false))
                .body("data.keepForDays", equalTo(400))
                .body("data.isCustomized", equalTo(true));
        as(operator).get(RETENTION + "/job-runs").then().statusCode(200).body("data.keepForDays", equalTo(400));

        as(loginMasterHTTP()).get("/v1/audit-log?event=retention.updated&subject=job-runs&size=1").then()
                .statusCode(200)
                .body("content[0].actorId", equalTo(operator.user().getId().toString()))
                .body("content[0].summary", containsString("changed how long job-runs stays"));

        as(operator).delete(RETENTION + "/job-runs").then().statusCode(200)
                .body("data.keepForDays", equalTo(90))
                .body("data.isCustomized", equalTo(false));
    }

    @ParameterizedTest
    @CsvSource({"183, must be at least 184 for a log", "0, must be greater than or equal to 1",
            "36501, must be less than or equal to 36500"})
    @DisplayName("keeps every log for six months at least, and nothing for ever by mistake")
    void refuses(int days, String message) {
        as(operator).body(Map.of("keepForDays", days)).put(RETENTION + "/request-log").then().statusCode(400)
                .body("errors[0].field", equalTo("keepForDays"))
                .body("errors[0].message", startsWith(message));
    }

    @Test
    @DisplayName("knows no other history")
    void unknown() {
        as(operator).get(RETENTION + "/cooking").then().statusCode(404);
    }

    @Test
    @DisplayName("lets nobody look or change without the permission")
    void needsPermission() {
        TokenResponse user = createUserHTTP();
        as(user).get(RETENTION).then().statusCode(403);
        as(user).body(Map.of("keepForDays", 400)).put(RETENTION + "/inbox").then().statusCode(403);
        as(user).delete(RETENTION + "/inbox").then().statusCode(403);

        TokenResponse reader = createOperatorHTTP("retention:read");
        as(reader).body(Map.of("keepForDays", 400)).put(RETENTION + "/inbox").then().statusCode(403);
    }
}
