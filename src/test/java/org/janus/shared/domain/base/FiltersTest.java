package org.janus.shared.domain.base;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.ws.rs.QueryParam;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.reliability.domain.entity.InboxEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Modifier;
import java.util.UUID;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@DisplayName("Every filter of a listing")
class FiltersTest extends BaseTest {

    static Stream<Named<Class<?>>> filters() {
        return new ClassFileImporter().importPackages("org.janus").stream()
                .filter(type -> type.isAssignableTo(FilterBaseDTO.class) || type.getSimpleName().endsWith("FilterDTO"))
                .map(JavaClass::reflect)
                .map(type -> Named.of(type.getSimpleName(), type));
    }

    @ParameterizedTest
    @MethodSource("filters")
    @DisplayName("comes from the query parameter with the same name")
    void comesFromTheUrl(Class<?> filter) {
        assertThat(filter.getDeclaredFields())
                .filteredOn(field -> !Modifier.isStatic(field.getModifiers()))
                .allSatisfy(field -> assertThat(field.getAnnotation(QueryParam.class))
                        .as("@QueryParam of %s", field.getName())
                        .isNotNull()
                        .extracting(QueryParam::value)
                        .isEqualTo(field.getName()));
    }

    private ValidatableResponse list(String path, String filter, Object value) {
        return given()
                .header("Authorization", "Bearer " + loginMasterHTTP().token())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .queryParam(filter, value)
                .get(path)
                .then().statusCode(200);
    }

    @Test
    @DisplayName("narrows the roles")
    void roles() {
        RoleEntity role = initRole();
        initRole();

        list("/v1/role", "slug", role.getSlug())
                .body("content.id", contains(role.getId().toString()));
    }

    @Test
    @DisplayName("narrows the permissions of the roles")
    void rolePermissions() {
        RoleEntity role = initRole();
        UUID permissionId = permissionRepository.findByName("View Users").orElseThrow().getId();
        RolePermissionEntity grant = rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId()).permissionId(permissionId).build());

        list("/v1/role-permission", "roleId", role.getId())
                .body("content.id", contains(grant.getId().toString()));
    }

    @Test
    @DisplayName("narrows the roles of the users")
    void userRoles() {
        UserEntity user = initUser();
        UserRoleEntity assignment = initUserRole(user.getId(), initRole().getId(), null);

        list("/v1/user-role", "userId", user.getId())
                .body("content.id", contains(assignment.getId().toString()))
                .body("content.roleId", contains(assignment.getRoleId().toString()));
    }

    @Test
    @DisplayName("narrows the messages of the inbox")
    void inbox() {
        InboxEntity message = initInbox();
        initInbox();

        list("/v1/inbox", "messageKey", message.getMessageKey())
                .body("content.id", contains(message.getId().toString()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/v1/audit-log?outcome=NOPE", "/v1/audit-log?from=yesterday", "/v1/audit-log?size=many", "/v1/user-role?userId=1"})
    @DisplayName("is wrong, and not something that does not exist, with a value that it cannot have")
    void invalidValue(String path) {
        given()
                .header("Authorization", "Bearer " + loginMasterHTTP().token())
                .get(path)
                .then().statusCode(400)
                .body("detail", equalTo("A parameter of the query has an invalid value"));
    }

    @Test
    @DisplayName("is not to blame when the path has something that cannot exist")
    void invalidPath() {
        given()
                .header("Authorization", "Bearer " + loginMasterHTTP().token())
                .get("/v1/user/1")
                .then().statusCode(404);
    }
}
