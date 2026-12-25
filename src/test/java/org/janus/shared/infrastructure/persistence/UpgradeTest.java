package org.janus.shared.infrastructure.persistence;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;

/**
 * {@code upgrade/first-version.sql} is what the first version wrote in its database, and this version starts with it.
 */
@QuarkusTest
@TestProfile(UpgradeTest.FirstVersion.class)
@DisplayName("A database of the first version")
class UpgradeTest extends BaseTest {

    private static final String OLD_MASTER = "admin@gmail.com";
    private static final String OLD_PASSWORD = "FirstPassword123!";

    @Test
    @DisplayName("keeps the users, with their passwords and roles")
    void users() {
        String ana = logIn("ana@example.org", OLD_PASSWORD);

        as(ana).get("/v1/user/me").then()
                .statusCode(200)
                .body("data.fullName", equalTo("Ana Maria Souza"));
        as(ana).get("/v1/access/me").then()
                .statusCode(200)
                .body("data.roles", contains("billing"))
                .body("data.permissions", contains("billing:read"));
    }

    @Test
    @DisplayName("keeps the operator, who may do everything that is new too")
    void operator() {
        as(master()).get("/v1/access/me").then()
                .statusCode(200)
                .body("data.roles", hasItem("master"))
                .body("data.permissions", hasItems("users:create", "sessions:read", "social-logins:read"));
    }

    @Test
    @DisplayName("lets nobody in who had left, and gives the e-mail back")
    void deletedUsers() {
        attempt("bia@example.org", OLD_PASSWORD).statusCode(401);

        request().body(Map.of("email", "bia@example.org", "fullName", "Bia Lima", "password", PASSWORD))
                .post("/v1/auth/register").then()
                .statusCode(201);
    }

    @Test
    @DisplayName("speaks English")
    void names() {
        List<String> roles = as(master()).get("/v1/role").then().statusCode(200).extract().path("content.name");
        List<String> permissions = as(master()).queryParam("size", 100).get("/v1/permission").then()
                .statusCode(200)
                .extract().path("content.name");

        assertThat(roles).containsExactlyInAnyOrder("MASTER", "ADMINISTRATOR", "USER", "Billing");
        assertThat(permissions).contains("Create User", "Read users of billing")
                .allMatch(name -> name.chars().allMatch(letter -> letter < 128), "in English")
                .noneMatch(name -> name.startsWith("Criar") || name.startsWith("Visualizar"));
    }

    @Test
    @DisplayName("forgets the permissions of what does not exist anymore")
    void oldPermissions() {
        as(master()).queryParam("size", 100).get("/v1/permission").then()
                .statusCode(200)
                .body("content.slug", hasItem("inbox:read"))
                .body("content.slug", not(hasItem("reliability:inbox:read")))
                .body("content.slug", not(hasItem("refresh-tokens:revoke")));
    }

    private String master() {
        return logIn(OLD_MASTER, "MasterPassword123!");
    }

    private String logIn(String email, String password) {
        return attempt(email, password)
                .statusCode(200)
                .body("data.status", equalTo("AUTHENTICATED"))
                .extract().path("data.token");
    }

    private ValidatableResponse attempt(String email, String password) {
        return request().body(Map.of("email", email, "password", password)).post("/v1/auth/login").then();
    }

    /**
     * The first version came until the migration 8. Flyway goes on from there.
     */
    public static class FirstVersion implements QuarkusTestProfile {

        private static final List<String> MIGRATIONS = List.of(
                "V1__set_table_schema", "V2__create_inbox_table", "V3__user_password_history_table",
                "V4__audit_logs_table", "V5__outbox_table", "V6__api_key_table", "V7__login_attempts_table",
                "V8__new_tables_table");

        @Override
        public Map<String, String> getConfigOverrides() {
            String scripts = Stream.concat(
                            MIGRATIONS.stream().map(name -> "db/migrations/" + name + ".sql"),
                            Stream.of("upgrade/first-version.sql"))
                    .collect(joining(","));
            return Map.of(
                    "quarkus.datasource.devservices.init-script-path", scripts,
                    "quarkus.flyway.baseline-on-migrate", "true",
                    "quarkus.flyway.baseline-version", String.valueOf(MIGRATIONS.size()));
        }
    }
}
