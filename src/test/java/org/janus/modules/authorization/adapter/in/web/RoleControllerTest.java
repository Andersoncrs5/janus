package org.janus.modules.authorization.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/role")
class RoleControllerTest extends BaseTest {

    private static final String PATH = "/v1/role";

    private TokenResponse master;

    @BeforeEach
    void setUp() {
        master = loginMasterHTTP();
    }

    /**
     * @param key makes every value one that nobody else has
     */
    private static Map<String, Object> role(String key, Map<String, Object> changes) {
        Map<String, Object> role = new HashMap<>(Map.of(
                "name", "Role " + key, "slug", "role-" + key, "description", "Tests " + key));
        role.putAll(changes);
        return role;
    }

    private String key() {
        return generateRandomString().toLowerCase();
    }

    @Test
    @DisplayName("creates a role that is active and not of the system")
    void creates() {
        String key = key();

        String id = as(master).body(role(key, Map.of())).when().post(PATH)
                .then().statusCode(201).extract().path("data.id");

        as(master).when().get(PATH + "/" + id).then().statusCode(200)
                .body("data.name", equalTo("Role " + key))
                .body("data.slug", equalTo("role-" + key))
                .body("data.description", equalTo("Tests " + key))
                .body("data.isActive", equalTo(true))
                .body("data.isSystem", equalTo(false));
    }

    @Test
    @DisplayName("answers with the trace of the request")
    void traces() {
        String traceId = "0af7651916cd43dd8448eb211c80319c";

        as(master).header("traceparent", "00-" + traceId + "-b7ad6b7169203331-01")
                .body(role(key(), Map.of()))
                .when().post(PATH)
                .then().statusCode(201)
                .body("traceId", equalTo(traceId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"slug", "name"})
    @DisplayName("lets no role have, now or later, the same as another one:")
    void repeated(String field) {
        RoleDTO other = createRoleHTTTP(master);
        Map<String, Object> same = Map.of(field, field.equals("slug") ? other.getSlug() : other.getName());

        as(master).body(role(key(), same)).when().post(PATH).then().statusCode(409)
                .body("detail", containsString(field));
        as(master).body(same).when().patch(PATH + "/" + createRoleHTTTP(master).getId()).then().statusCode(409)
                .body("detail", containsString(field));
    }

    @Test
    @DisplayName("lets no role have, now or later, an empty name")
    void emptyName() {
        as(master).body(role(key(), Map.of("name", ""))).when().post(PATH).then().statusCode(400)
                .body("errors.field", contains("name"));
        as(master).body(Map.of("name", "")).when().patch(PATH + "/" + createRoleHTTTP(master).getId())
                .then().statusCode(400)
                .body("errors.field", contains("name"));
    }

    @Test
    @DisplayName("changes only what the operator sent")
    void updates() {
        RoleDTO role = createRoleHTTTP(master);
        String key = key();

        as(master).body(Map.of("name", "New " + key, "isActive", false))
                .when().patch(PATH + "/" + role.getId())
                .then().statusCode(200)
                .body("data.id", equalTo(role.getId().toString()))
                .body("data.name", equalTo("New " + key))
                .body("data.isActive", equalTo(false))
                .body("data.slug", equalTo(role.getSlug()))
                .body("data.description", equalTo(role.getDescription()));
    }

    @Test
    @DisplayName("deletes a role, which nobody finds again")
    void deletes() {
        String path = PATH + "/" + createRoleHTTTP(master).getId();

        as(master).when().delete(path).then().statusCode(200);

        as(master).when().get(path).then().statusCode(404);
        as(master).when().delete(path).then().statusCode(404);
        as(master).body(Map.of("name", "New")).when().patch(path).then().statusCode(404);
    }

    @Test
    @DisplayName("says whether somebody already has a name")
    void exists() {
        RoleDTO role = createRoleHTTTP(master);
        String path = PATH + "/exists/name";

        as(master).queryParam("name", role.getName()).when().get(path).then().statusCode(200).body("data", equalTo(true));
        as(master).queryParam("name", "Free " + key()).when().get(path).then().statusCode(200).body("data", equalTo(false));
        as(master).queryParam("name", "").when().get(path).then().statusCode(400);
    }

    @Test
    @DisplayName("finds the roles by what they are")
    void finds() {
        RoleDTO role = createRoleHTTTP(master);

        as(master).queryParam("name", role.getName()).queryParam("isActive", true)
                .when().get(PATH)
                .then().statusCode(200)
                .body("content.id", contains(role.getId().toString()));
        as(master).queryParam("name", role.getName()).queryParam("isActive", false)
                .when().get(PATH)
                .then().statusCode(200)
                .body("content", empty());
    }
}
