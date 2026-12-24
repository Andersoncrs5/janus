package org.janus.modules.audit.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("Refused requests")
class RefusedRequestsTest extends BaseTest {

    @Inject
    AuditLogRepository auditLog;

    @Inject
    JsonCodec json;

    private List<AuditRecord> refusedTo(TokenResponse user) {
        AuditFilter filter = AuditFilter.builder().actorId(user.user().getId()).outcome(Outcome.REFUSED).build();
        return auditLog.find(filter, null, 100).reversed();
    }

    private Object dataOf(AuditRecord record) {
        return json.read(record.data(), Map.class);
    }

    private static RequestSpecification as(TokenResponse user) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + user.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    @Test
    @DisplayName("are recorded with the permission that was missing, and without what the query asks for")
    void permission() {
        TokenResponse user = createUserHTTP();
        String other = "/v1/user/" + UUID.randomUUID();

        as(user).when().delete(other).then().statusCode(403);
        as(user).queryParam("email", "ana@example.org").when().get("/v1/user").then().statusCode(403);

        assertThat(refusedTo(user)).extracting(AuditRecord::event).containsOnly("request.refused");
        assertThat(refusedTo(user)).extracting(this::dataOf).containsExactly(
                Map.of("method", "DELETE", "path", other, "permission", "users:delete", "reason", "forbidden"),
                Map.of("method", "GET", "path", "/v1/user", "permission", "users:read", "reason", "forbidden"));
    }

    @Test
    @DisplayName("are recorded when the permission is there but the rules say no")
    void rules() {
        TokenResponse operator = createOperatorHTTP("users:update");
        TokenResponse stronger = createOperatorHTTP("users:update", "users:delete");
        String path = "/v1/user/" + stronger.user().getId() + "/deactivate";

        as(operator).when().post(path).then().statusCode(403);

        assertThat(refusedTo(operator)).extracting(this::dataOf).containsExactly(
                Map.of("method", "POST", "path", path, "permission", "users:update", "reason", "forbidden"));
    }

    @Test
    @DisplayName("say why somebody who is logged in could not do something with their own account")
    void ownAccount() {
        TokenResponse user = createUserHTTP();

        as(user).body(Map.of("password", "not the password")).when().post("/v1/auth/step-up").then().statusCode(403);

        assertThat(refusedTo(user)).extracting(this::dataOf).containsExactly(
                Map.of("method", "POST", "path", "/v1/auth/step-up", "reason", "wrong_password"));
    }

    @Test
    @DisplayName("are not what was wrong, does not exist or needs another login")
    void others() {
        TokenResponse user = createUserHTTP();

        as(user).when().delete("/v1/session/me/" + UUID.randomUUID()).then().statusCode(404);
        as(user).body("{}").when().put("/v1/auth/password").then().statusCode(400);
        loggedInAnHourAgo(user);
        as(user).when().delete("/v1/user").then().statusCode(401);

        assertThat(refusedTo(user)).isEmpty();
    }
}
