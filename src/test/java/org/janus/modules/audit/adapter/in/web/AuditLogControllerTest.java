package org.janus.modules.audit.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("The audit log")
class AuditLogControllerTest extends BaseTest {

    private static ValidatableResponse get(TokenResponse user, Map<String, ?> query) {
        return get(user, "", query);
    }

    private static ValidatableResponse get(TokenResponse user, String path, Map<String, ?> query) {
        return given()
                .header("Authorization", "Bearer " + user.token())
                .queryParams(query)
                .when().get("/v1/audit-log" + path).then();
    }

    @Test
    @DisplayName("tells an operator what happened to a user, the newest first and some at a time")
    void pages() {
        TokenResponse auditor = createOperatorHTTP("audit:read");
        TokenResponse user = createUserHTTP();
        UUID id = user.user().getId();

        Integer next = get(auditor, Map.of("subject", id, "size", 2)).statusCode(200)
                .body("content.event", contains("session.started", "device.registered"))
                .body("content[0].data.userId", equalTo(id.toString()))
                .body("content[0].data.sessionId", notNullValue())
                .body("content[0].outcome", equalTo("SUCCESS"))
                .body("content[0].actorType", equalTo("ANONYMOUS"))
                .body("content[0].ipAddress", equalTo("127.0.0.1"))
                .extract().path("next");

        get(auditor, Map.of("subject", id, "size", 2, "before", next)).statusCode(200)
                .body("content.event", contains("user-role.created", "user.created"))
                .body("next", nullValue());
    }

    @Test
    @DisplayName("finds the records by who, what, how, where and when")
    void filters() {
        TokenResponse auditor = createOperatorHTTP("audit:read", "roles:create", "roles:delete");
        OffsetDateTime before = OffsetDateTime.now();
        String role = createRoleHTTTP(auditor).getId().toString();
        UUID me = auditor.user().getId();

        get(auditor, Map.of("actorId", me, "event", "role.created")).body("content.subject", contains(role));
        get(auditor, Map.of("actorId", me, "event", "role.", "event_match", "STARTS_WITH"))
                .body("content.subject", contains(role))
                .body("content.summary", contains("The user " + me + " created the role " + role + "."));
        get(auditor, Map.of("actorId", me, "event", "role.d", "event_match", "STARTS_WITH")).body("content", empty());
        get(auditor, Map.of("actorId", me, "outcome", "SUCCESS", "ipAddress", "127.0.0.1"))
                .body("content.event", hasItem("role.created"));
        get(auditor, Map.of("actorId", me, "outcome", "REFUSED")).body("content", empty());
        get(auditor, Map.of("actorId", me, "occurredAt_min", before.toString())).body("content.event", hasItem("role.created"));
        get(auditor, Map.of("actorId", me, "occurredAt_max", before.toString()))
                .body("content.event", not(hasItem("role.created")));
    }

    @Test
    @DisplayName("is not for everybody")
    void permission() {
        get(createUserHTTP(), Map.of()).statusCode(403);
        get(createOperatorHTTP("audit:read"), Map.of("size", 101)).statusCode(400);
    }

    @Test
    @DisplayName("tells an operator whether somebody changed it")
    void integrity() {
        get(createOperatorHTTP("audit:read"), "/integrity", Map.of()).statusCode(200)
                .body("isIntact", equalTo(true))
                .body("records", notNullValue())
                .body("waiting", greaterThan(0))
                .body("lastPosition", notNullValue())
                .body("problems", empty());
        get(createUserHTTP(), "/integrity", Map.of()).statusCode(403);
    }
}
