package org.janus.modules.job.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/job")
class JobControllerTest extends BaseTest {

    private static final String JOB = "/v1/job/warn-of-expiring-api-keys";

    private TokenResponse operator;

    @BeforeEach
    void setUp() {
        operator = createOperatorHTTP("jobs:read", "jobs:run", "jobs:update");
    }

    @AfterEach
    void tearDown() {
        as(operator).delete(JOB + "/schedule").then().statusCode(200);
        as(operator).post(JOB + "/resume").then().statusCode(200);
    }

    @Test
    @DisplayName("lists the jobs")
    void list() {
        as(operator).get("/v1/job").then().statusCode(200)
                .body("data.name", hasItems("check-audit-log", "delete-old-rows", "rotate-signing-keys"))
                .body("data.find { it.name == 'rotate-signing-keys' }.cron", equalTo("0 20 3 * * ?"));
        as(operator).get("/v1/job/cook").then().statusCode(404);
    }

    @Test
    @DisplayName("runs a job now, and says what it did and who wanted it")
    void run() {
        String id = as(operator).post(JOB + "/run").then().statusCode(202)
                .body("data.status", equalTo("RUNNING"))
                .extract().path("data.id");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                as(operator).get(JOB + "/run/" + id).then().statusCode(200)
                        .body("data.status", equalTo("SUCCEEDED"))
                        .body("data.report", endsWith("keys stop working soon"))
                        .body("data.trigger", equalTo("OPERATOR"))
                        .body("data.startedBy.type", equalTo("USER"))
                        .body("data.startedBy.id", equalTo(operator.user().getId().toString()))
                        .body("data.traceId", matchesPattern("[0-9a-f]{32}")));
        as(operator).get(JOB + "/run?status=SUCCEEDED").then().statusCode(200)
                .body("content.id", hasItem(id));
        as(operator).get(JOB).then().statusCode(200).body("data.lastRun.id", equalTo(id));
        as(operator).get("/v1/job/delete-old-rows/run/" + id).then().statusCode(404);
        as(operator).get("/v1/job/run?job=" + JOB.substring("/v1/job/".length())).then().statusCode(200)
                .body("content.id", hasItem(id));
        as(operator).get("/v1/job/run?job=delete-old-rows").then().statusCode(200)
                .body("content.id", not(hasItem(id)));
    }

    @Test
    @DisplayName("pauses a job, changes when it runs, and lets it run again")
    void changes() {
        as(operator).post(JOB + "/pause").then().statusCode(200)
                .body("data.isEnabled", equalTo(false)).body("data.nextRunAt", nullValue());
        as(operator).body(Map.of("cron", "0 0 5 * * ?")).put(JOB + "/schedule").then().statusCode(200)
                .body("data.cron", equalTo("0 0 5 * * ?")).body("data.isCustomized", equalTo(true));
        as(operator).post(JOB + "/resume").then().statusCode(200)
                .body("data.isEnabled", equalTo(true)).body("data.nextRunAt", containsString("T05:00:00Z"));
        as(operator).delete(JOB + "/schedule").then().statusCode(200)
                .body("data.cron", equalTo("0 0 12 * * ?")).body("data.isCustomized", equalTo(false));
        as(operator).body(Map.of("cron", "tonight")).put(JOB + "/schedule").then().statusCode(400)
                .body("errors[0].field", equalTo("cron"));
        as(loginMasterHTTP()).get("/v1/audit-log?event=job.updated&subject=warn-of-expiring-api-keys").then()
                .statusCode(200).body("content[0].actorId", equalTo(operator.user().getId().toString()));
    }
}
