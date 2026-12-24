package org.janus.modules.identity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@DisplayName("Who administers users")
class UserAdministrationTest extends BaseTest {

    private static final String NEW_PASSWORD = "a password from the operator";

    private TokenResponse operator;
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        operator = createOperatorHTTP("users:update");
        user = createUserHTTP();
    }

    private ValidatableResponse setPassword(UUID userId, String password) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + operator.token())
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("password", password))
                .when().put("/v1/user/" + userId + "/password").then();
    }

    private static int login(TokenResponse somebody, String password) {
        return given()
                .contentType(ContentType.JSON)
                .body(new LoginUserDTO(somebody.user().getEmail(), password))
                .when().post("/v1/auth/login").statusCode();
    }

    @Test
    @DisplayName("gives a user another password, which ends their sessions")
    void setsPassword() {
        setPassword(user.user().getId(), NEW_PASSWORD).statusCode(200).body("data", nullValue());

        given().header("Authorization", "Bearer " + user.token())
                .when().get("/v1/user/me").then().statusCode(401);
        assertThat(login(user, PASSWORD)).isEqualTo(401);
        assertThat(login(user, NEW_PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("does not change the password of somebody who can do more, nor their own")
    void limits() {
        TokenResponse stronger = createOperatorHTTP("users:update", "users:delete");

        setPassword(stronger.user().getId(), NEW_PASSWORD).statusCode(403);
        setPassword(operator.user().getId(), NEW_PASSWORD).statusCode(403)
                .body("detail", equalTo("Change your own password with the current one"));

        assertThat(login(stronger, PASSWORD)).isEqualTo(200);
        assertThat(login(operator, PASSWORD)).isEqualTo(200);
    }

    @Test
    @DisplayName("gets 404 for a user who does not exist and 400 for no password")
    void invalid() {
        setPassword(UUID.randomUUID(), NEW_PASSWORD).statusCode(404);
        setPassword(user.user().getId(), " ").statusCode(400).body("errors.field", contains("password"));
    }
}
