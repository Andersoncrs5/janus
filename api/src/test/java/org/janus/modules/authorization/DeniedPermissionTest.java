package org.janus.modules.authorization;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("A denied permission")
class DeniedPermissionTest extends BaseTest {

    private RoleEntity roleWith(PermissionEffectEnum effect) {
        RoleEntity role = initRole();
        PermissionEntity permission = permissionRepository.findByName("View Users").orElseThrow();
        rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId()).permissionId(permission.getId()).effect(effect).build());
        return role;
    }

    private int listUsersWith(PermissionEffectEnum... effects) {
        UUID userId = createUserHTTP().user().getId();
        for (PermissionEffectEnum effect : effects) {
            initUserRole(userId, roleWith(effect).getId(), null);
        }
        String email = userRepository.findById(userId).orElseThrow().getEmail();
        String token = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .body(Map.of("email", email, "password", PASSWORD))
                .post("/v1/auth/login")
                .then().statusCode(200)
                .extract().path("data.token");
        return given()
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .get("/v1/user")
                .statusCode();
    }

    @Test
    @DisplayName("is refused even when another role of the user allows it")
    void denyWinsOverAllow() {
        assertThat(listUsersWith(PermissionEffectEnum.ALLOW)).isEqualTo(200);
        assertThat(listUsersWith(PermissionEffectEnum.DENY)).isEqualTo(403);
        assertThat(listUsersWith(PermissionEffectEnum.ALLOW, PermissionEffectEnum.DENY)).isEqualTo(403);
    }
}
