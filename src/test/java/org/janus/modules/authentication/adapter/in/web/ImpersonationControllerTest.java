package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.application.dto.userrole.UserRoleFilterDTO;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("An operator who acts as a user")
class ImpersonationControllerTest extends BaseTest {

    private static final String REASON = "Ticket 4512, the profile does not open";

    private TokenResponse operator;
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        operator = createOperatorHTTP("users:impersonate", "users:read", "audit:read");
        user = createUserHTTP();
    }

    private static ValidatableResponse impersonate(TokenResponse operator, UUID userId, String reason) {
        return as(operator).body(Map.of("reason", reason))
                .post("/v1/user/" + userId + "/impersonation").then();
    }

    private String tokenAsUser() {
        return impersonate(operator, user.user().getId(), REASON).statusCode(201).extract().path("data.token");
    }

    private static int statusOf(String token) {
        return as(token).get("/v1/user/me").statusCode();
    }

    @Test
    @DisplayName("sees what the user sees, and gets no refresh token")
    void sees() {
        String token = impersonate(operator, user.user().getId(), REASON)
                .statusCode(201)
                .body("data.user.id", equalTo(user.user().getId().toString()))
                .body("data.refreshToken", nullValue())
                .extract().path("data.token");

        as(token).get("/v1/user/me").then().statusCode(200)
                .body("data.id", equalTo(user.user().getId().toString()));
        as(token).get("/v1/access/me").then().statusCode(200)
                .body("data.id", equalTo(user.user().getId().toString()))
                .body("data.operatorId", equalTo(operator.user().getId().toString()));
        as(token).get("/v1/access/verify").then().statusCode(204)
                .header("X-Janus-Subject", user.user().getId().toString())
                .header("X-Janus-Operator", operator.user().getId().toString());
    }

    @Test
    @DisplayName("is the one who did it, in the audit log, whoever's account it was")
    void isRecorded() {
        String token = tokenAsUser();

        as(token).body(Map.of("fullName", "Fixed by the support"))
                .patch("/v1/user").then().statusCode(200);

        as(operator).queryParam("actingAs", user.user().getId()).get("/v1/audit-log").then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].event", equalTo("user.updated"))
                .body("content[0].actorType", equalTo("OPERATOR"))
                .body("content[0].actorId", equalTo(operator.user().getId().toString()))
                .body("content[0].summary", equalTo("The user %s, acting as the user %s, changed the user %s: fullName."
                        .formatted(operator.user().getId(), user.user().getId(), user.user().getId())));
        as(operator).queryParam("subject", user.user().getId()).queryParam("event", "session.impersonated")
                .get("/v1/audit-log").then()
                .body("content[0].actorId", equalTo(operator.user().getId().toString()))
                .body("content[0].summary", containsString(REASON));
    }

    @Test
    @DisplayName("is seen by the user, with the reason, but neither the name nor the address")
    void userKnows() {
        tokenAsUser();

        as(user).get("/v1/session/me").then().statusCode(200)
                .body("data", hasSize(2))
                .body("data.find { !it.current }.operatorReason", equalTo(REASON))
                .body("data.find { !it.current }.ipAddress", nullValue())
                .body("data.find { it.current }.operatorReason", nullValue());
        as(user).queryParam("size", 1).get("/v1/audit-log/me").then().statusCode(200)
                .body("content[0].event", equalTo("session.impersonated"))
                .body("content[0].by", equalTo("OPERATOR"))
                .body("content[0].ipAddress", nullValue());
    }

    @Test
    @DisplayName("is out as soon as they are done, and the user is not")
    void logsOut() {
        String token = tokenAsUser();

        as(token).post("/v1/auth/logout").then().statusCode(200);

        assertThat(statusOf(token)).isEqualTo(401);
        assertThat(statusOf(user.token())).isEqualTo(200);
    }

    @Test
    @DisplayName("is out when the user ends the session")
    void userEndsIt() {
        String token = tokenAsUser();

        as(user).delete("/v1/session/me").then().statusCode(200).body("data", equalTo(1));

        assertThat(statusOf(token)).isEqualTo(401);
    }

    @Test
    @DisplayName("is out of every account when they log out everywhere themselves")
    void operatorIsOut() {
        String token = tokenAsUser();

        as(operator).post("/v1/auth/logout-all").then().statusCode(200);

        assertThat(statusOf(token)).isEqualTo(401);
    }

    @Test
    @DisplayName("is out at once when they lose the permission")
    void losesPermission() {
        String token = tokenAsUser();
        assertThat(statusOf(token)).isEqualTo(200);

        UserRoleFilterDTO rolesOfOperator = new UserRoleFilterDTO();
        rolesOfOperator.setUserId(operator.user().getId());
        userRoleRepository.findAll(rolesOfOperator).getContent()
                .forEach(grant -> userRoleRepository.deleteById(grant.getId()));

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(statusOf(token)).isEqualTo(401));
        assertThat(statusOf(user.token())).isEqualTo(200);
    }

    @Test
    @DisplayName("never gets into the account of who can do more than them, nor into their own")
    void limits() {
        UserDTO stronger = createOperatorHTTP("users:delete").user();

        impersonate(operator, stronger.getId(), REASON).statusCode(403)
                .body("detail", containsString("users:delete"));
        impersonate(operator, operator.user().getId(), REASON).statusCode(403);
        impersonate(operator, UUID.randomUUID(), REASON).statusCode(404);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "         ", "help"})
    @DisplayName("has to say why")
    void needsReason(String reason) {
        impersonate(operator, user.user().getId(), reason).statusCode(400);
    }
}
