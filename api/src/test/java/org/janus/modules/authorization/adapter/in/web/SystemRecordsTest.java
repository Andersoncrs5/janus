package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("A record of the system")
class SystemRecordsTest extends BaseTest {

    @ParameterizedTest(name = "role {0}")
    @ValueSource(strings = {SystemRoles.MASTER, SystemRoles.ADMIN, SystemRoles.USER})
    @DisplayName("cannot be changed or deleted, not even by the master")
    void role(String slug) {
        RoleEntity role = roleRepository.findBySlug(slug).orElseThrow();

        as(loginMasterHTTP()).body(Map.of("isActive", false)).patch("/v1/role/" + role.getId())
                .then().statusCode(403).body("detail", equalTo("System roles cannot be changed"));
        as(loginMasterHTTP()).delete("/v1/role/" + role.getId())
                .then().statusCode(403).body("detail", equalTo("System roles cannot be deleted"));

        assertThat(roleRepository.findById(role.getId()).orElseThrow())
                .returns(role.getVersion(), RoleEntity::getVersion)
                .returns(true, RoleEntity::getIsActive);
    }

    @Test
    @DisplayName("cannot be changed or deleted when it is a permission")
    void permission() {
        PermissionEntity permission = permissionRepository.findByName("View Users").orElseThrow();

        as(loginMasterHTTP()).body(Map.of("slug", "something:else")).patch("/v1/permission/" + permission.getId())
                .then().statusCode(403).body("detail", equalTo("System permissions cannot be changed"));
        as(loginMasterHTTP()).delete("/v1/permission/" + permission.getId())
                .then().statusCode(403).body("detail", equalTo("System permissions cannot be deleted"));

        assertThat(permissionRepository.findById(permission.getId()).orElseThrow())
                .returns(permission.getVersion(), PermissionEntity::getVersion)
                .returns("users:read", PermissionEntity::getSlug);
    }

    @Test
    @DisplayName("is never created or marked by a client")
    void markFromClient() {
        String slug = "reports:" + UUID.randomUUID();
        Map<String, Object> permission = Map.of("name", slug, "slug", slug, "module", "AUDIT",
                "resource", "AUDIT_LOG", "action", slug.replace(':', '-'));
        Map<String, Object> marked = new HashMap<>(permission);
        marked.put("isSystem", true);

        as(loginMasterHTTP()).body(marked).post("/v1/permission")
                .then().statusCode(400).body("errors.field", contains("isSystem"));
        String id = as(loginMasterHTTP()).body(permission).post("/v1/permission")
                .then().statusCode(201).body("data.isSystem", equalTo(false))
                .extract().path("data.id");
        as(loginMasterHTTP()).body(Map.of("isSystem", true)).patch("/v1/permission/" + id)
                .then().statusCode(400).body("errors.field", contains("isSystem"));
    }
}
