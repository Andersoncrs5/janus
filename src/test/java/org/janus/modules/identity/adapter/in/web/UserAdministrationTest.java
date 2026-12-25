package org.janus.modules.identity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("Who administers users")
class UserAdministrationTest extends BaseTest {

    private static final String NEW_PASSWORD = "a password from the operator";

    private TokenResponse operator;
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        operator = createOperatorHTTP("users:create", "users:read", "users:update", "users:delete");
        user = createUserHTTP();
    }

    private RequestSpecification asOperator() {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + operator.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private static String path(TokenResponse somebody) {
        return "/v1/user/" + somebody.user().getId();
    }

    private static ValidatableResponse login(String email, String password) {
        return given()
                .contentType(ContentType.JSON)
                .body(new LoginUserDTO(email, password))
                .when().post("/v1/auth/login").then();
    }

    private static ValidatableResponse login(TokenResponse somebody, String password) {
        return login(somebody.user().getEmail(), password);
    }

    private static int whoAmI(TokenResponse somebody) {
        return given().header("Authorization", "Bearer " + somebody.token()).get("/v1/user/me").statusCode();
    }

    @Test
    @DisplayName("creates a user, who logs in with the default role")
    void creates() {
        String email = "created." + UUID.randomUUID() + "@example.com";

        String id = asOperator()
                .body(new CreateUserDTO(email, null, "Created By Operator", PASSWORD))
                .when().post("/v1/user")
                .then().statusCode(201)
                .body("data.email", equalTo(email))
                .body("data.fullName", equalTo("Created By Operator"))
                .extract().path("data.id");

        login(email, PASSWORD).statusCode(200)
                .body("data.user.id", equalTo(id))
                .body("data.roles", contains("user"));
    }

    @Test
    @DisplayName("sees and changes a user")
    void updates() {
        asOperator().body(Map.of("fullName", "Name By Operator"))
                .when().patch(path(user))
                .then().statusCode(200).body("data.fullName", equalTo("Name By Operator"));

        asOperator().when().get(path(user))
                .then().statusCode(200)
                .body("data.id", equalTo(user.user().getId().toString()))
                .body("data.fullName", equalTo("Name By Operator"))
                .body("data.username", equalTo(user.user().getUsername()));
    }

    @Test
    @DisplayName("deactivates a user, whose sessions end, and activates them again")
    void deactivates() {
        asOperator().when().post(path(user) + "/deactivate").then().statusCode(200);

        assertThat(whoAmI(user)).isEqualTo(401);
        login(user, PASSWORD).statusCode(403).body("code", equalTo("account_not_active"));

        asOperator().when().post(path(user) + "/activate").then().statusCode(200);

        assertThat(whoAmI(user)).isEqualTo(401);
        login(user, PASSWORD).statusCode(200);
    }

    @Test
    @DisplayName("deletes a user, whose sessions end")
    void deletes() {
        asOperator().when().delete(path(user)).then().statusCode(200);

        assertThat(whoAmI(user)).isEqualTo(401);
        login(user, PASSWORD).statusCode(401);
        asOperator().when().get(path(user)).then().statusCode(404);
    }

    @Test
    @DisplayName("gives a user another password, which ends their sessions")
    void setsPassword() {
        asOperator().body(Map.of("password", NEW_PASSWORD))
                .when().put(path(user) + "/password")
                .then().statusCode(200).body("data", nullValue());

        assertThat(whoAmI(user)).isEqualTo(401);
        login(user, PASSWORD).statusCode(401);
        login(user, NEW_PASSWORD).statusCode(200);
    }

    @Test
    @DisplayName("does nothing to somebody who can do more")
    void limits() {
        TokenResponse stronger = createOperatorHTTP(
                "users:create", "users:read", "users:update", "users:delete", "roles:create");

        asOperator().body(Map.of("fullName", "Changed")).when().patch(path(stronger)).then().statusCode(403);
        asOperator().body(Map.of("password", NEW_PASSWORD)).when().put(path(stronger) + "/password")
                .then().statusCode(403);
        asOperator().when().post(path(stronger) + "/deactivate").then().statusCode(403);
        asOperator().when().delete(path(stronger)).then().statusCode(403);

        assertThat(whoAmI(stronger)).isEqualTo(200);
        login(stronger, PASSWORD).statusCode(200).body("data.user.fullName", equalTo(stronger.user().getFullName()));
    }

    @Test
    @DisplayName("cannot lock themselves out")
    void themselves() {
        asOperator().when().post(path(operator) + "/deactivate").then().statusCode(403)
                .body("detail", equalTo("You cannot deactivate your own account"));
        asOperator().body(Map.of("password", NEW_PASSWORD)).when().put(path(operator) + "/password")
                .then().statusCode(403)
                .body("detail", equalTo("Change your own password with the current one"));

        assertThat(whoAmI(operator)).isEqualTo(200);
    }

    @Test
    @DisplayName("gets 404 for a user who does not exist and 400 for what is not valid")
    void invalid() {
        String unknown = "/v1/user/" + UUID.randomUUID();

        asOperator().when().get(unknown).then().statusCode(404);
        asOperator().when().delete(unknown).then().statusCode(404);
        asOperator().when().post(unknown + "/activate").then().statusCode(404);
        asOperator().body(Map.of("password", " ")).when().put(path(user) + "/password")
                .then().statusCode(400).body("errors.field", contains("password"));
        asOperator().body(new CreateUserDTO("not an e-mail", null, null, "x".repeat(200))).when().post("/v1/user")
                .then().statusCode(400).body("errors.field", containsInAnyOrder("email", "password"));
        asOperator().body(new CreateUserDTO(user.user().getEmail(), null, null, PASSWORD)).when().post("/v1/user")
                .then().statusCode(409);
    }

    @Test
    @DisplayName("creates a user without a password, who chooses it with a link and has nothing more to confirm")
    void invites() {
        String email = "invited." + UUID.randomUUID() + "@example.com";
        asOperator().body(Map.of("email", email)).when().post("/v1/user").then().statusCode(201);
        login(email, PASSWORD).statusCode(401);

        given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("token", tokenIn(lastMailTo(email, "Choose your password")), "password", PASSWORD))
                .when().post("/v1/auth/password-reset/complete").then().statusCode(200);

        login(email, PASSWORD).statusCode(200).body("data.user.isEmailVerified", equalTo(true));
        assertThat(mailbox.getMailsSentTo(email)).hasSize(1);
    }
}
