package org.janus.shared.domain.filter;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import org.janus.modules.apikey.application.dto.ApiKeyColumn;
import org.janus.modules.authentication.application.dto.session.SessionColumn;
import org.janus.modules.authorization.application.dto.group.GroupColumn;
import org.janus.modules.authorization.application.dto.group.GroupMemberColumn;
import org.janus.modules.authorization.application.dto.permission.PermissionColumn;
import org.janus.modules.authorization.application.dto.role.RoleColumn;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionColumn;
import org.janus.modules.authorization.application.dto.userrole.UserRoleColumn;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.device.application.dto.DeviceColumn;
import org.janus.modules.identity.application.dto.user.UserColumn;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.job.application.dto.JobRunColumn;
import org.janus.modules.oauth.application.dto.client.OAuthClientColumn;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterColumn;
import org.janus.modules.reliability.application.dto.inbox.InboxColumn;
import org.janus.modules.reliability.application.dto.outbox.OutboxColumn;
import org.janus.shared.domain.page.SortColumn;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static java.util.Map.entry;
import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@QuarkusTest
@Tag("integration")
@DisplayName("Every filter of a listing")
class FiltersTest extends BaseTest {

    /**
     * Every list, with the enum of its columns.
     */
    private static final Map<String, Class<? extends SortColumn>> LISTS = Map.ofEntries(
            entry("/v1/user", UserColumn.class),
            entry("/v1/role", RoleColumn.class),
            entry("/v1/permission", PermissionColumn.class),
            entry("/v1/role-permission", RolePermissionColumn.class),
            entry("/v1/user-role", UserRoleColumn.class),
            entry("/v1/group", GroupColumn.class),
            entry("/v1/group/{group}/member", GroupMemberColumn.class),
            entry("/v1/session", SessionColumn.class),
            entry("/v1/device", DeviceColumn.class),
            entry("/v1/device/user", DeviceColumn.class),
            entry("/v1/api-key", ApiKeyColumn.class),
            entry("/v1/oauth-client", OAuthClientColumn.class),
            entry("/v1/inbox", InboxColumn.class),
            entry("/v1/dead-letter", DeadLetterColumn.class),
            entry("/v1/outbox", OutboxColumn.class),
            entry("/v1/job/run", JobRunColumn.class),
            entry("/v1/job/delete-old-rows/run", JobRunColumn.class));

    static Stream<Named<Class<?>>> filters() {
        return classes(type -> type.getSimpleName().endsWith("FilterDTO"));
    }

    static Stream<Named<Class<?>>> pages() {
        return classes(type -> type.isAssignableTo(PageFilterDTO.class)
                && !type.isEquivalentTo(PageFilterDTO.class) && !type.isEquivalentTo(FilterBaseDTO.class));
    }

    static Stream<Named<Class<?>>> columns() {
        return classes(type -> type.isAssignableTo(SortColumn.class) && type.isEnum()
                && !type.getPackageName().startsWith("org.janus.shared"));
    }

    static Stream<Arguments> lists() {
        return LISTS.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(list -> arguments(list.getKey(), list.getValue()));
    }

    private static Stream<Named<Class<?>>> classes(Predicate<JavaClass> wanted) {
        return new ClassFileImporter().importPackages("org.janus").stream()
                .filter(wanted)
                .map(JavaClass::reflect)
                .map(type -> Named.of(type.getSimpleName(), type));
    }

    private static List<Field> fieldsOf(Class<?> filter) {
        return Stream.of(filter.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .toList();
    }

    private static String parameterOf(Field field) {
        return field.getAnnotation(QueryParam.class).value();
    }

    @Nested
    @DisplayName("follows the rules")
    class Rules {

        @ParameterizedTest
        @MethodSource("org.janus.shared.domain.filter.FiltersTest#filters")
        @DisplayName("has the names of its fields, with _min, _max and _match at the end")
        void names(Class<?> filter) {
            assertThat(fieldsOf(filter)).allSatisfy(field -> assertThat(parameterOf(field))
                    .isEqualTo(field.getName().replaceFirst("(?<=.)(Min|Max|Match)$", "_$1")
                            .replace("_Min", "_min").replace("_Max", "_max").replace("_Match", "_match")));
        }

        @ParameterizedTest
        @MethodSource("org.janus.shared.domain.filter.FiltersTest#filters")
        @DisplayName("looks for dates and numbers from one to another")
        void ranges(Class<?> filter) {
            Set<String> names = FilterParameters.of(filter).names();

            assertThat(fieldsOf(filter))
                    .filteredOn(field -> parameterOf(field).matches(".*_(min|max)|.*At"))
                    .allSatisfy(field -> {
                        String base = parameterOf(field).replaceFirst("_(min|max)$", "");
                        assertThat(names).contains(base + "_min", base + "_max");
                        assertThat(field.getType()).isIn(OffsetDateTime.class, Long.class, Integer.class);
                    });
        }

        @ParameterizedTest
        @MethodSource("org.janus.shared.domain.filter.FiltersTest#filters")
        @DisplayName("has a limit for every text and for every set")
        void limits(Class<?> filter) {
            assertThat(fieldsOf(filter))
                    .filteredOn(field -> field.getType() == String.class || field.getType() == Set.class)
                    .allSatisfy(field -> assertThat(field.getAnnotation(Size.class)).as(field.getName()).isNotNull());
        }

        @ParameterizedTest
        @MethodSource("org.janus.shared.domain.filter.FiltersTest#filters")
        @DisplayName("says how it looks for a text when nobody else does")
        void matches(Class<?> filter) throws ReflectiveOperationException {
            Object empty = filter.getConstructor().newInstance();

            assertThat(fieldsOf(filter))
                    .filteredOn(field -> field.getType() == TextMatch.class)
                    .allSatisfy(field -> {
                        assertThat(FilterParameters.of(filter).read(empty, parameterOf(field))).isNotNull();
                        assertThat(filter.getDeclaredField(field.getName().replaceFirst("Match$", "")).getType())
                                .isEqualTo(String.class);
                    });
        }

        @ParameterizedTest
        @MethodSource("org.janus.shared.domain.filter.FiltersTest#pages")
        @DisplayName("can be sorted by the columns of an enum")
        void columnsOfEnum(Class<?> filter) {
            assertThat(filter.getAnnotation(SortableBy.class)).isNotNull();
            assertThat(LISTS).containsValue(filter.getAnnotation(SortableBy.class).value());
        }

        @ParameterizedTest
        @MethodSource("org.janus.shared.domain.filter.FiltersTest#columns")
        @DisplayName("calls the columns as the answer calls them")
        void namesOfColumns(Class<? extends SortColumn> columns) {
            assertThat(columns.getEnumConstants()).allSatisfy(column -> assertThat(column.getColumn())
                    .isEqualTo(column.getValue().replaceAll("(?=[A-Z])", "_").toLowerCase(Locale.ROOT)));
        }
    }

    @Nested
    @DisplayName("sorts")
    class Sorting {

        @ParameterizedTest
        @MethodSource("org.janus.shared.domain.filter.FiltersTest#lists")
        @DisplayName("by any of its columns, and by all of them together")
        void allColumns(String path, Class<? extends SortColumn> columns) {
            String all = Stream.of(columns.getEnumConstants()).map(SortColumn::getValue).collect(joining(","));

            list(path, "orders", all);
            list(path, "orders", all.replace(",", ":desc,") + ":asc");
        }

        @Test
        @DisplayName("by the moment of its creation when nobody says how")
        void byDefault() {
            UserEntity older = initUser();
            UserEntity newer = initUser();

            list("/v1/user", "size", 2)
                    .body("content.id", contains(newer.getId().toString(), older.getId().toString()));
        }

        @Test
        @DisplayName("by nothing that it does not have")
        void unknownColumn() {
            refused("/v1/role?orders=name,password")
                    .body("errors.field", contains("orders"))
                    .body("errors.message", contains(startsWith("'password' is not one of id, name, slug,")));
        }

        @Test
        @DisplayName("and does not run what somebody writes in the place of a column")
        void templates() {
            refused("/v1/role?orders=%24%7B7*7%7D%7Bsize%7D")
                    .body("errors.message", contains(startsWith("'${7*7}{size}' is not one of")));
        }
    }

    @Nested
    @DisplayName("refuses")
    class Refusals {

        @ParameterizedTest
        @CsvSource({
                "/v1/user?version_min=3&version_max=2, version_min, must not be more than version_max",
                "/v1/user?createdAt_min=2026-02-01T00:00:00Z&createdAt_max=2026-01-01T00:00:00Z, createdAt_min, must not be more than createdAt_max",
                "/v1/request-log?status_min=500&status_max=400, status_min, must not be more than status_max",
                "/v1/audit-log?occurredAt_min=2026-02-01T00:00:00Z&occurredAt_max=2026-01-01T00:00:00Z, occurredAt_min, must not be more than occurredAt_max",
                "/v1/role?version_min=-1, version_min, must be greater than or equal to 0",
                "/v1/role?name=ab, name, needs at least 3 characters for CONTAINS",
                "/v1/role?name=ab&name_match=ENDS_WITH, name, needs at least 3 characters for ENDS_WITH",
                "/v1/role?size=101, size, must be less than or equal to 100",
                "/v1/role?page=-1, page, must be greater than or equal to 0"})
        @DisplayName("what does not fit together, and names the parameter")
        void inconsistent(String path, String parameter, String message) {
            refused(path)
                    .body("errors.field", contains(parameter))
                    .body("errors.message", contains(message));
        }

        @Test
        @DisplayName("a parameter that it does not have, because it would leave everything in the list")
        void unknownParameter() {
            refused("/v1/job/delete-old-rows/run?state=FAILED")
                    .body("errors.field", contains("state"))
                    .body("errors.message", contains(startsWith("is not one of finishedAt_max, finishedAt_min,")));
        }

        @Test
        @DisplayName("a text that is longer than what it looks for")
        void longText() {
            refused("/v1/user?email=" + "a".repeat(321)).body("errors.field", contains("email"));
        }
    }

    private ValidatableResponse refused(String path) {
        return given()
                .header("Authorization", "Bearer " + loginMasterHTTP().token())
                .urlEncodingEnabled(false)
                .get(path)
                .then().statusCode(400);
    }

    @Nested
    @DisplayName("looks for a text")
    class Texts {

        private final String name = "match-" + UUID.randomUUID();
        private RoleEntity role;

        @BeforeEach
        void insertRole() {
            role = roleRepository.insert(RoleEntity.builder().name(name).slug(name).build());
        }

        @ParameterizedTest
        @CsvSource({
                "EXACT, 0, 42, true", "EXACT, 0, 41, false",
                "STARTS_WITH, 0, 20, true", "STARTS_WITH, 1, 42, false",
                "ENDS_WITH, 20, 42, true", "ENDS_WITH, 0, 41, false",
                "CONTAINS, 5, 35, true"})
        @DisplayName("where somebody wants it")
        void where(TextMatch match, int from, int to, boolean found) {
            given()
                    .header("Authorization", "Bearer " + loginMasterHTTP().token())
                    .queryParam("name", name.substring(from, to))
                    .queryParam("name_match", match)
                    .get("/v1/role")
                    .then().statusCode(200)
                    .body("content.id", found ? contains(role.getId().toString()) : empty());
        }
    }

    private ValidatableResponse list(String path, String filter, Object value) {
        return given()
                .header("Authorization", "Bearer " + loginMasterHTTP().token())
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .queryParam(filter, value)
                .get(path.replace("{group}", initGroup().getId().toString()))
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

    @ParameterizedTest
    @ValueSource(strings = {
            "/v1/audit-log?outcome=NOPE",
            "/v1/audit-log?occurredAt_min=yesterday",
            "/v1/audit-log?size=many",
            "/v1/role?name_match=NEAR",
            "/v1/user?version_min=few",
            "/v1/user-role?userId=1"})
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
