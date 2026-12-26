package org.janus.modules.access.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import jakarta.ws.rs.core.Application;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.janus.modules.oauth.OAuthClientSamples.service;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/access")
class AccessControllerTest extends BaseTest {

    private RoleEntity roleThatNeedsSecondFactor() {
        return roleRepository.findBySlug("needs-second-factor").orElseGet(() -> {
            RoleEntity role = createSampleRole("Needs second factor", "needs-second-factor");
            role.setSlug("needs-second-factor");
            roleRepository.insert(role);
            initGrant(role, "users:read");
            return role;
        });
    }

    @Nested
    @DisplayName("of who asks")
    class Own {

        @Test
        @DisplayName("tells who has the token, what they may do and until when")
        void me() {
            TokenResponse operator = createOperatorHTTP("users:read", "roles:read");

            as(operator).get("/v1/access/me").then().statusCode(200)
                    .body("data.type", equalTo("SESSION"))
                    .body("data.id", equalTo(operator.user().getId().toString()))
                    .body("data.credentialId", notNullValue())
                    .body("data.roles", hasItem("user"))
                    .body("data.permissions", hasItems("roles:read", "users:read"))
                    .body("data.secondFactorMissing", equalTo(false))
                    .body("data.loggedInAt", notNullValue())
                    .body("data.expiresAt", notNullValue());
        }

        @Test
        @DisplayName("tells an application the same about itself")
        void application() {
            Application billing = register(service("users:read").audiences(List.of("janus")));

            as(tokenOf(billing)).get("/v1/access/me").then().statusCode(200)
                    .body("data.type", equalTo("APPLICATION"))
                    .body("data.id", equalTo(billing.client().getId().toString()))
                    .body("data.roles", empty())
                    .body("data.permissions", contains("users:read"))
                    .body("data.loggedInAt", nullValue());
        }

        @ParameterizedTest
        @ValueSource(strings = {"/v1/access/me", "/v1/access/verify", "/v1/access/verify?permission=users:read",
                "/v1/access/me?audience=orders-api"})
        @DisplayName("knows nobody with a token that is not good")
        void wrongToken(String path) {
            as("not.a.token").get(path).then().statusCode(401)
                    .header("WWW-Authenticate", containsString("invalid_token"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/access/me", "/v1/access/verify", "/v1/access/verify?audience=orders-api"})
    @DisplayName("asks who comes without a token for one: ")
    void anonymous(String path) {
        request().get(path).then().statusCode(401)
                .header("WWW-Authenticate", equalTo("Bearer realm=\"janus\""));
    }

    @Test
    @DisplayName("answers no question of who comes without a token")
    void anonymousQuestion() {
        request().body(Map.of("roles", List.of("user"))).post("/v1/access/check").then().statusCode(401);
    }

    @Nested
    @DisplayName("/verify")
    class Verify {

        private TokenResponse operator;

        @BeforeEach
        void setUp() {
            operator = createOperatorHTTP("users:read", "roles:read");
        }

        private ValidatableResponse verify(String query) {
            return as(operator).get("/v1/access/verify" + query).then();
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "", "?permission=users:read", "?role=user", "?permission=users:read&permission=roles:read",
                "?role=user&permission=users:read&match=ALL", "?role=admin&permission=users:read&match=ANY"})
        @DisplayName("lets in, and tells the gateway who it is")
        void allowed(String query) {
            verify(query).statusCode(204)
                    .header("X-Janus-Subject", equalTo(operator.user().getId().toString()))
                    .header("X-Janus-Subject-Type", equalTo("SESSION"))
                    .header("X-Janus-Roles", containsString("user"))
                    .header("Cache-Control", equalTo("no-store"));
        }

        @ParameterizedTest
        @CsvSource({
                "?permission=users:delete, This needs the permission users:delete",
                "?role=admin&permission=users:read, This needs the role admin",
                "?role=admin&role=master&match=ANY, This needs the role admin or the role master"
        })
        @DisplayName("says what is missing")
        void refused(String query, String detail) {
            verify(query).statusCode(403)
                    .header("X-Janus-Subject", nullValue())
                    .body("detail", equalTo(detail));
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "?permision=users:delete", "?match=SOME", "?role=user&extra=1", "?permission=", "?role= ", "?audience="})
        @DisplayName("does not guess what a wrong question means, because the answer would let somebody in")
        void wrongQuestion(String query) {
            verify(query).statusCode(400);
        }

        @Test
        @DisplayName("answers a gateway that repeats the headers of a request that is not for Janus")
        void otherHeaders() {
            as(operator).header("Origin", "https://shop.example.com")
                    .contentType("multipart/form-data; boundary=x").accept("image/png")
                    .get("/v1/access/verify").then()
                    .statusCode(204)
                    .header("Access-Control-Allow-Origin", nullValue());
            as(operator).contentType("text/csv").accept("image/png")
                    .get("/v1/access/verify?role=admin").then().statusCode(403);
        }

        @Test
        @DisplayName("asks for a second factor when it is what keeps the user out")
        void secondFactor() {
            TokenResponse careful = createUserHTTP();
            initUserRole(careful.user().getId(), roleThatNeedsSecondFactor().getId(), null);

            as(careful).get("/v1/access/verify?permission=users:read").then().statusCode(401)
                    .header("WWW-Authenticate", containsString("insufficient_user_authentication"));
            as(careful).get("/v1/access/verify").then().statusCode(204);
        }
    }

    @Nested
    @DisplayName("/check")
    class Check {

        @Test
        @DisplayName("answers about each role and each permission of who asks")
        void own() {
            as(createOperatorHTTP("users:read"))
                    .body(Map.of(
                            "roles", List.of("user", "admin"),
                            "permissions", List.of("users:read", "users:delete")))
                    .post("/v1/access/check").then().statusCode(200)
                    .body("data.allowed", equalTo(false))
                    .body("data.roles.user", equalTo(true))
                    .body("data.roles.admin", equalTo(false))
                    .body("data.permissions.'users:read'", equalTo(true))
                    .body("data.permissions.'users:delete'", equalTo(false));
        }

        @Test
        @DisplayName("may be happy with one of them")
        void any() {
            as(createOperatorHTTP("users:read"))
                    .body(Map.of("permissions", List.of("users:read", "users:delete"), "match", "ANY"))
                    .post("/v1/access/check").then().statusCode(200).body("data.allowed", equalTo(true));
        }

        @ParameterizedTest
        @ValueSource(strings = {"{}", "{\"roles\": []}", "{\"permission\": [\"users:delete\"]}",
                "{\"roles\": [\"user\"], \"permision\": [\"users:delete\"]}", "{\"roles\": [\" \"]}",
                "{\"roles\": [\"user\"], \"match\": \"SOME\"}"})
        @DisplayName("does not guess what a wrong question means")
        void wrongQuestion(String question) {
            as(createUserHTTP()).body(question).post("/v1/access/check").then().statusCode(400);
        }
    }

    @Nested
    @DisplayName("with a token that is for another API")
    class ForAnotherApi {

        private String token;

        @BeforeEach
        void setUp() {
            token = tokenOf(register(service("users:read").audiences(List.of("orders-api"))));
        }

        @Test
        @DisplayName("answers who says which API it is")
        void theirs() {
            as(token).get("/v1/access/verify?audience=orders-api&permission=users:read").then().statusCode(204)
                    .header("X-Janus-Subject-Type", equalTo("APPLICATION"));
            as(token).get("/v1/access/me?audience=orders-api").then().statusCode(200)
                    .body("data.permissions", contains("users:read"));
            as(token).body(Map.of("permissions", List.of("users:read")))
                    .post("/v1/access/check?audience=orders-api").then().statusCode(200)
                    .body("data.allowed", equalTo(true));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "?audience=janus", "?audience=stock-api"})
        @DisplayName("refuses it to everybody else, so nobody uses a token that an application gave to another")
        void notTheirs(String query) {
            as(token).get("/v1/access/verify" + query).then().statusCode(401)
                    .header("WWW-Authenticate", containsString("invalid_token"));
        }

        @Test
        @DisplayName("does not take the token of a login in Janus for it")
        void session() {
            as(createUserHTTP()).get("/v1/access/verify?audience=orders-api").then().statusCode(401);
        }
    }

    @Nested
    @DisplayName("/user/{userId}")
    class OfUser {

        private String system;
        private UserEntity user;
        private RoleEntity role;

        @BeforeEach
        void setUp() {
            system = tokenOf(register(service("access:read").audiences(List.of("janus"))));
            user = initUser();
            role = initRoleWith("users:read");
            initUserRole(user.getId(), role.getId(), null);
        }

        @Test
        @DisplayName("tells a system what a user may do, and which role lets them")
        void finds() {
            as(system).get("/v1/access/user/" + user.getId()).then().statusCode(200)
                    .body("data.userId", equalTo(user.getId().toString()))
                    .body("data.isActive", equalTo(true))
                    .body("data.permissions", contains("users:read"))
                    .body("data.grants.permission", contains("users:read"))
                    .body("data.grants[0].role", equalTo(role.getSlug()))
                    .body("data.grants[0].effect", equalTo("ALLOW"));
        }

        @Test
        @DisplayName("answers a system about a user")
        void checks() {
            as(system).body(Map.of("permissions", List.of("users:read")))
                    .post("/v1/access/user/" + user.getId() + "/check").then().statusCode(200)
                    .body("data.allowed", equalTo(true));
            as(system).body(Map.of("permissions", List.of("users:delete")))
                    .post("/v1/access/user/" + user.getId() + "/check").then().statusCode(200)
                    .body("data.allowed", equalTo(false));
        }

        @Test
        @DisplayName("knows nothing about somebody who is no user")
        void unknown() {
            as(system).get("/v1/access/user/" + UUID.randomUUID()).then().statusCode(404);
            as(system).body(Map.of("roles", List.of("user")))
                    .post("/v1/access/user/" + UUID.randomUUID() + "/check").then().statusCode(404);
        }
    }
}
