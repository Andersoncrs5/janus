package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.application.dto.permission.PermissionDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/permission")
class PermissionControllerTest extends BaseTest {

    private static final String PATH = "/v1/permission";

    private TokenResponse master;

    @BeforeEach
    void setUp() {
        master = loginMasterHTTP();
    }

    /**
     * @param key makes every value one that nobody else has
     */
    private static Map<String, Object> permission(String key, Map<String, Object> changes) {
        Map<String, Object> permission = new HashMap<>(Map.of(
                "name", "Name " + key,
                "slug", "slug-" + key,
                "module", "IDENTITY",
                "resource", "USER",
                "action", "action-" + key,
                "riskLevel", "HIGH"));
        permission.putAll(changes);
        return permission;
    }

    private String key() {
        return generateRandomString().toLowerCase();
    }

    @Test
    @DisplayName("creates a permission that is active and not of the system")
    void creates() {
        String key = key();

        String id = as(master).body(permission(key, Map.of("description", "Reads", "metadata", "{\"team\": \"x\"}")))
                .when().post(PATH)
                .then().statusCode(201).extract().path("data.id");

        as(master).get(PATH + "/" + id).then().statusCode(200)
                .body("data.name", equalTo("Name " + key))
                .body("data.slug", equalTo("slug-" + key))
                .body("data.description", equalTo("Reads"))
                .body("data.module", equalTo("IDENTITY"))
                .body("data.resource", equalTo("USER"))
                .body("data.action", equalTo("action-" + key))
                .body("data.riskLevel", equalTo("HIGH"))
                .body("data.isActive", equalTo(true))
                .body("data.isSystem", equalTo(false));
    }

    static Stream<Arguments> repeated() {
        return Stream.of(
                argumentSet("slug", (Function<PermissionDTO, Map<String, Object>>) other ->
                        Map.of("slug", other.getSlug()), "slug"),
                argumentSet("name", (Function<PermissionDTO, Map<String, Object>>) other ->
                        Map.of("name", other.getName()), "name"),
                argumentSet("module, resource and action", (Function<PermissionDTO, Map<String, Object>>) other ->
                        Map.of("action", other.getAction()), "module, resource, and action"));
    }

    @ParameterizedTest
    @MethodSource("repeated")
    @DisplayName("lets no permission have, now or later, the same as another one:")
    void repeated(Function<PermissionDTO, Map<String, Object>> same, String field) {
        Map<String, Object> changes = same.apply(createPermissionHTTP(master));

        as(master).body(permission(key(), changes)).when().post(PATH).then().statusCode(409)
                .body("detail", containsString(field));
        as(master).body(changes).when().patch(PATH + "/" + createPermissionHTTP(master).getId()).then().statusCode(409)
                .body("detail", containsString(field));
    }

    @Test
    @DisplayName("changes only what the operator sent")
    void updates() {
        PermissionDTO permission = createPermissionHTTP(master);
        String key = key();

        as(master).body(Map.of("name", "New " + key, "riskLevel", "CRITICAL"))
                .when().patch(PATH + "/" + permission.getId())
                .then().statusCode(200)
                .body("data.id", equalTo(permission.getId().toString()))
                .body("data.name", equalTo("New " + key))
                .body("data.riskLevel", equalTo("CRITICAL"))
                .body("data.slug", equalTo(permission.getSlug()))
                .body("data.action", equalTo(permission.getAction()));
    }

    @Test
    @DisplayName("deletes a permission, which nobody finds again")
    void deletes() {
        PermissionDTO permission = createPermissionHTTP(master);
        String path = PATH + "/" + permission.getId();

        as(master).when().delete(path).then().statusCode(200);

        as(master).when().get(path).then().statusCode(404).body("detail", equalTo("Permission not found"));
        as(master).when().delete(path).then().statusCode(404).body("detail", equalTo("Permission not found"));
        as(master).body(Map.of("name", "New")).when().patch(path).then().statusCode(404)
                .body("detail", equalTo("Permission not found"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "slug"})
    @DisplayName("says whether somebody already has a")
    void exists(String field) {
        PermissionDTO permission = createPermissionHTTP(master);
        String taken = field.equals("name") ? permission.getName() : permission.getSlug();
        String path = PATH + "/exists/" + field;

        as(master).queryParam(field, taken).when().get(path).then().statusCode(200).body("data", equalTo(true));
        as(master).queryParam(field, "free-" + key()).when().get(path).then().statusCode(200).body("data", equalTo(false));
        as(master).when().get(path).then().statusCode(400);
    }

    @Test
    @DisplayName("finds the permissions by what they are about")
    void finds() {
        PermissionDTO permission = createPermissionHTTP(master);

        as(master).queryParam("name", permission.getName())
                .queryParam("slug", permission.getSlug())
                .queryParam("action", permission.getAction())
                .queryParam("module", "IDENTITY")
                .queryParam("resource", "USER", "ROLE")
                .queryParam("riskLevel", "LOW")
                .when().get(PATH)
                .then().statusCode(200)
                .body("content.id", contains(permission.getId().toString()));
        as(master).queryParam("name", permission.getName()).queryParam("module", "AUDIT")
                .when().get(PATH)
                .then().statusCode(200)
                .body("content", empty());
    }

    @Test
    @DisplayName("knows the permissions of any application, whose parts have the names that it gives them")
    void otherApplications() {
        String key = key();
        String id = as(master).body(permission(key, Map.of("module", "billing", "resource", "credit-note")))
                .when().post(PATH)
                .then().statusCode(201)
                .body("data.module", equalTo("BILLING"))
                .body("data.resource", equalTo("CREDIT_NOTE"))
                .extract().path("data.id");

        as(master).queryParam("slug", "slug-" + key).queryParam("module", "Billing").queryParam("resource", "credit-note")
                .when().get(PATH)
                .then().statusCode(200)
                .body("content.id", contains(id));
        as(master).body(permission(key(), Map.of("module", "Billing", "resource", "credit_note", "action", "action-" + key)))
                .when().post(PATH).then().statusCode(409);
    }
}
