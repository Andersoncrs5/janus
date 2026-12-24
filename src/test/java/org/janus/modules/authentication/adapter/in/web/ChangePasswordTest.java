package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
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
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@DisplayName("PUT /v1/auth/password")
class ChangePasswordTest extends BaseTest {

    private static final String NEW_PASSWORD = "another horse and battery";

    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
    }

    private static RequestSpecification as(String token) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private ValidatableResponse change(String current, String password) {
        return as(user.token())
                .body(Map.of("currentPassword", current, "password", password))
                .when().put("/v1/auth/password").then();
    }

    private ExtractableResponse<Response> login(String password) {
        return given()
                .contentType(ContentType.JSON)
                .body(new LoginUserDTO(user.user().getEmail(), password))
                .when().post("/v1/auth/login").then().extract();
    }

    private static int whoAmI(String token) {
        return as(token).get("/v1/user/me").statusCode();
    }

    @Test
    @DisplayName("changes the password, ends every session and gives a new one")
    void changes() {
        String phone = login(PASSWORD).path("data.token");

        String renewed = change(PASSWORD, NEW_PASSWORD).statusCode(200).extract().path("data.token");

        assertThat(whoAmI(renewed)).isEqualTo(200);
        assertThat(whoAmI(user.token())).isEqualTo(401);
        assertThat(whoAmI(phone)).isEqualTo(401);
        assertThat(login(PASSWORD).statusCode()).isEqualTo(401);
        assertThat(login(NEW_PASSWORD).statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("needs the current password, and does not let anybody guess it")
    void wrongPassword() {
        for (int i = 0; i < 5; i++) {
            change("wrong password", NEW_PASSWORD).statusCode(403)
                    .body("code", equalTo("wrong_password"))
                    .body("detail", equalTo("The current password is wrong"));
        }

        change(PASSWORD, NEW_PASSWORD).statusCode(429).header("Retry-After", notNullValue());
        assertThat(whoAmI(user.token())).isEqualTo(200);
    }

    @Test
    @DisplayName("refuses a password that the user had before")
    void repeatedPassword() {
        change(PASSWORD, PASSWORD).statusCode(400)
                .body("code", equalTo("repeated_password"))
                .body("errors.message", contains("must not be one of your last passwords"));

        assertThat(login(PASSWORD).statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("refuses a weak password")
    void weakPassword() {
        change(PASSWORD, "password1234").statusCode(400)
                .body("code", equalTo("weak_password"))
                .body("errors.field", contains("password"));

        assertThat(whoAmI(user.token())).isEqualTo(200);
    }
}
