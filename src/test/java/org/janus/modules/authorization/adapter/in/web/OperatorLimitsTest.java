package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@DisplayName("An operator")
class OperatorLimitsTest extends BaseTest {

    private TokenResponse target;
    private TokenResponse operator;

    @BeforeEach
    void setUp() {
        target = createUserHTTP();
        operator = createUserHTTP();
        initUserRole(operator.user().getId(),
                roleWith("role-permissions:assign", "role-permissions:revoke", "user-roles:assign", "user-roles:revoke").getId(),
                null);
        operator = login(operator);
    }

    private TokenResponse login(TokenResponse user) {
        return as(null).body(Map.of("email", user.user().getEmail(), "password", "12345678"))
                .post("/v1/auth/login")
                .then().statusCode(200)
                .extract().jsonPath().getObject("data", TokenResponse.class);
    }

    private RequestSpecification as(TokenResponse user) {
        RequestSpecification request = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString());
        return user == null ? request : request.header("Authorization", "Bearer " + user.token());
    }

    private UUID permissionId(String slug) {
        return permissionRepository.findAll().stream()
                .filter(permission -> permission.getSlug().equals(slug))
                .findFirst().orElseThrow().getId();
    }

    private RoleEntity roleWith(String... slugs) {
        RoleEntity role = initRole();
        for (String slug : slugs) {
            grant(role, slug);
        }
        return role;
    }

    private RolePermissionEntity grant(RoleEntity role, String slug) {
        return rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId()).permissionId(permissionId(slug)).build());
    }

    private ValidatableResponse grantTo(RoleEntity role, String slug) {
        return as(operator).body(Map.of("roleId", role.getId(), "permissionId", permissionId(slug), "effect", "ALLOW"))
                .post("/v1/role-permission").then();
    }

    private ValidatableResponse assign(TokenResponse by, String userId, RoleEntity role) {
        return as(by).body(Map.of("userId", userId, "roleId", role.getId())).post("/v1/user-role").then();
    }

    private RoleEntity systemRole(String slug) {
        return roleRepository.findBySlug(slug).orElseThrow();
    }

    @Test
    @DisplayName("grants only the permissions they have")
    void grantsOnlyWhatTheyHave() {
        RoleEntity role = initRole();

        grantTo(role, "user-roles:assign").statusCode(201);
        grantTo(role, "users:delete").statusCode(403)
                .body("detail", equalTo("You cannot manage a permission that you do not have: users:delete"));

        assertThat(rolePermissionRepository.findAllByRoleId(role.getId())).singleElement()
                .returns(permissionId("user-roles:assign"), RolePermissionEntity::getPermissionId);
    }

    @Test
    @DisplayName("revokes only the permissions they have")
    void revokesOnlyWhatTheyHave() {
        RoleEntity role = initRole();
        RolePermissionEntity theirs = grant(role, "user-roles:assign");
        RolePermissionEntity other = grant(role, "users:delete");

        as(operator).delete("/v1/role-permission/" + theirs.getId()).then().statusCode(200);
        as(operator).delete("/v1/role-permission/" + other.getId()).then().statusCode(403);
        as(operator).body(Map.of("effect", "DENY")).patch("/v1/role-permission/" + other.getId())
                .then().statusCode(403);

        assertThat(rolePermissionRepository.findAllByRoleId(role.getId())).singleElement()
                .returns(other.getId(), RolePermissionEntity::getId)
                .returns(PermissionEffectEnum.ALLOW, RolePermissionEntity::getEffect);
    }

    @Test
    @DisplayName("assigns only the roles that give nothing beyond what they have")
    void assignsOnlyWhatTheyHave() {
        String userId = target.user().getId().toString();

        assign(operator, userId, roleWith("user-roles:assign", "role-permissions:assign")).statusCode(201);
        assign(operator, userId, roleWith("user-roles:assign", "users:delete", "audit:read")).statusCode(403)
                .body("detail", equalTo(
                        "You cannot assign a role with permissions that you do not have: audit:read, users:delete"));
    }

    @Test
    @DisplayName("needs to be a master to assign or revoke the admin role, however many permissions they have")
    void adminRole() {
        String userId = target.user().getId().toString();
        RoleEntity admin = systemRole(SystemRoles.ADMIN);

        assign(operator, userId, admin).statusCode(403)
                .body("detail", equalTo("Only a master can assign the admin role"));
        String assignmentId = assign(loginMasterHTTP(), userId, admin).statusCode(201).extract().path("data.id");
        as(operator).delete("/v1/user-role/" + assignmentId).then().statusCode(403)
                .body("detail", equalTo("Only a master can revoke the admin role"));
    }

    @Test
    @DisplayName("cannot touch the master role, not even as a master")
    void masterRole() {
        TokenResponse master = loginMasterHTTP();
        RoleEntity role = systemRole(SystemRoles.MASTER);
        RolePermissionEntity grant = rolePermissionRepository.findAllByRoleId(role.getId()).getFirst();
        String unchangeable = "The permissions of the master role cannot be changed";

        assign(master, target.user().getId().toString(), role).statusCode(403)
                .body("detail", equalTo("The master role is assigned only by the configuration"));
        as(master).body(Map.of("effect", "DENY")).patch("/v1/role-permission/" + grant.getId())
                .then().statusCode(403).body("detail", equalTo(unchangeable));
        as(master).delete("/v1/role-permission/" + grant.getId())
                .then().statusCode(403).body("detail", equalTo(unchangeable));

        assertThat(rolePermissionRepository.findById(grant.getId()).orElseThrow().getEffect())
                .isEqualTo(PermissionEffectEnum.ALLOW);
    }

    @Test
    @DisplayName("cannot use a role or a permission that was deleted")
    void deletedRecords() {
        RoleEntity role = initRole();
        roleRepository.deleteById(role.getId());

        grantTo(role, "user-roles:assign").statusCode(404)
                .body("detail", equalTo("Role not found with ID: " + role.getId()));
        assign(operator, target.user().getId().toString(), role).statusCode(404);
    }
}
