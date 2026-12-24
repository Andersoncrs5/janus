package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@DisplayName("A record of the system")
class SystemRecordsTest extends BaseTest {

    private RequestSpecification asMaster() {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + loginMasterHTTP().token())
                .header("Idempotency-Key", UUID.randomUUID().toString());
    }

    @ParameterizedTest(name = "role {0}")
    @ValueSource(strings = {SystemRoles.MASTER, SystemRoles.ADMIN, SystemRoles.USER})
    @DisplayName("cannot be changed or deleted, not even by the master")
    void role(String slug) {
        RoleEntity role = roleRepository.findBySlug(slug).orElseThrow();

        asMaster().body(Map.of("isActive", false)).patch("/v1/role/" + role.getId())
                .then().statusCode(403).body("detail", equalTo("System roles cannot be changed"));
        asMaster().delete("/v1/role/" + role.getId())
                .then().statusCode(403).body("detail", equalTo("System roles cannot be deleted"));

        assertThat(roleRepository.findById(role.getId()).orElseThrow())
                .returns(role.getVersion(), RoleEntity::getVersion)
                .returns(true, RoleEntity::getIsActive);
    }

    @Test
    @DisplayName("cannot be changed or deleted when it is a permission")
    void permission() {
        PermissionEntity permission = permissionRepository.findByName("View Users").orElseThrow();

        asMaster().body(Map.of("slug", "something:else")).patch("/v1/permission/" + permission.getId())
                .then().statusCode(403).body("detail", equalTo("System permissions cannot be changed"));
        asMaster().delete("/v1/permission/" + permission.getId())
                .then().statusCode(403).body("detail", equalTo("System permissions cannot be deleted"));

        assertThat(permissionRepository.findById(permission.getId()).orElseThrow())
                .returns(permission.getVersion(), PermissionEntity::getVersion)
                .returns("users:read", PermissionEntity::getSlug);
    }

    @Test
    @DisplayName("is never created or marked by a client")
    void markFromClient() {
        String slug = "reports:" + UUID.randomUUID();
        String id = asMaster()
                .body(Map.of("name", slug, "slug", slug, "module", "AUDIT", "resource", "AUDIT_LOG",
                        "action", slug.replace(':', '-'), "isSystem", true))
                .post("/v1/permission")
                .then().statusCode(201).body("data.isSystem", equalTo(false))
                .extract().path("data.id");

        asMaster().body(Map.of("isSystem", true, "description", "Reads reports")).patch("/v1/permission/" + id)
                .then().statusCode(200)
                .body("data.isSystem", equalTo(false))
                .body("data.description", equalTo("Reads reports"));
    }
}
