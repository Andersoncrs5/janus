package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/user-role")
class UserRoleControllerTest extends BaseTest {

    private static final String PATH = "/v1/user-role";

    private TokenResponse master;
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        master = loginMasterHTTP();
        user = createUserHTTP();
    }

    private ValidatableResponse assign(UUID userId, UUID roleId) {
        Map<String, Object> assignment = new HashMap<>();
        assignment.put("userId", userId);
        assignment.put("roleId", roleId);
        return as(master).body(assignment).when().post(PATH).then();
    }

    private ValidatableResponse remove(UUID assignmentId) {
        return as(master).when().delete(PATH + "/" + assignmentId).then();
    }

    private UUID systemRole(String slug) {
        return roleRepository.findBySlug(slug).orElseThrow().getId();
    }

    @Test
    @DisplayName("gives a role to a user once, and takes it away")
    void assigns() {
        UUID userId = user.user().getId();
        UUID roleId = createRoleHTTTP(master).getId();
        List<String> questions = List.of("/exists/" + userId + "/" + roleId, "/exists/active/" + userId + "/" + roleId);

        questions.forEach(question ->
                as(master).when().get(PATH + question).then().statusCode(200).body("data", equalTo(false)));

        String id = assign(userId, roleId).statusCode(201)
                .body("data.userId", equalTo(userId.toString()))
                .body("data.roleId", equalTo(roleId.toString()))
                .extract().path("data.id");
        questions.forEach(question ->
                as(master).when().get(PATH + question).then().statusCode(200).body("data", equalTo(true)));
        assign(userId, roleId).statusCode(409).body("detail", equalTo("The user already has this role assigned"));

        remove(UUID.fromString(id)).statusCode(200);
        questions.forEach(question ->
                as(master).when().get(PATH + question).then().statusCode(200).body("data", equalTo(false)));
        remove(UUID.fromString(id)).statusCode(404);
    }

    @Test
    @DisplayName("lets who has the role master give and take away the one of the operators")
    void administrators() {
        String id = assign(user.user().getId(), systemRole(SystemRoles.ADMIN)).statusCode(201).extract().path("data.id");

        remove(UUID.fromString(id)).statusCode(200);
    }

    @Test
    @DisplayName("gives nothing to who does not exist, and no role that does not")
    void unknown() {
        assign(UUID.randomUUID(), createRoleHTTTP(master).getId()).statusCode(404);
        assign(user.user().getId(), UUID.randomUUID()).statusCode(404);
    }

    @Test
    @DisplayName("does not give a role that is not active")
    void inactive() {
        assign(user.user().getId(), initRole(false).getId()).statusCode(400);
    }

    @Test
    @DisplayName("lets nobody give a role to themselves")
    void own() {
        assign(master.user().getId(), createRoleHTTTP(master).getId()).statusCode(403)
                .body("detail", equalTo("Cannot assign roles to yourself"));
    }

    @Test
    @DisplayName("lets nobody give or take away the role master, which the configuration gives")
    void masterRole() {
        UUID masterRole = systemRole(SystemRoles.MASTER);

        assign(user.user().getId(), masterRole).statusCode(403)
                .body("detail", equalTo("The master role is assigned only by the configuration"));
        remove(initUserRole(user.user().getId(), masterRole, null).getId()).statusCode(403)
                .body("detail", equalTo("The master role cannot be revoked"));
    }

    @Test
    @DisplayName("needs to know who gets which role")
    void missing() {
        assign(null, UUID.randomUUID()).statusCode(400).body("errors.field", contains("userId"));
        assign(UUID.randomUUID(), null).statusCode(400).body("errors.field", contains("roleId"));
    }
}
