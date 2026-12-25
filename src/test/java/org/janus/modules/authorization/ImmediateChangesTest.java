package org.janus.modules.authorization;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("A change in the roles of a user")
class ImmediateChangesTest extends BaseTest {

    @Test
    @DisplayName("applies at once, without a new login")
    void appliesAtOnce() {
        TokenResponse user = createUserHTTP();
        RoleEntity role = initRole();
        rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId())
                .permissionId(permissionRepository.findByName("View Users").orElseThrow().getId())
                .build());
        assertThat(listUsers(user)).isEqualTo(403);

        UserRoleEntity assignment = initUserRole(user.user().getId(), role.getId(), null);
        assertThat(listUsers(user)).isEqualTo(200);

        userRoleRepository.deleteById(assignment.getId());
        assertThat(listUsers(user)).isEqualTo(403);
    }

    private static int listUsers(TokenResponse user) {
        return given()
                .header("Authorization", "Bearer " + user.token())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .get("/v1/user")
                .statusCode();
    }
}
