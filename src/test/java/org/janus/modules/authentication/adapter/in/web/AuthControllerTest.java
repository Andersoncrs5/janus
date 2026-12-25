package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/auth")
public class AuthControllerTest extends BaseTest {

    private final String url = "/v1/auth";

    @Nested
    @DisplayName("POST /v1/auth/login")
    public class Login {

        @Test
        @DisplayName("Should log user master in with success (200)")
        void loginMaster() {
            TokenResponse tokenResponse = loginMasterHTTP();
            assertThat(tokenResponse).isNotNull();
        }

        @Test
        @DisplayName("Should log user in with success (200)")
        void shouldSuccess() {
            TokenResponse tokenResponse = createUserHTTP();
            assertThat(tokenResponse).isNotNull();

            LoginUserDTO dto = new LoginUserDTO(
                    tokenResponse.user().getEmail(),
                    PASSWORD
            );

            LoginResponse login = given()
                    .contentType(ContentType.JSON)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .body(dto)
                    .when()
                    .post(url + "/login")
                    .then()
                    .statusCode(200)
                    .extract()
                    .jsonPath()
                    .getObject("data", LoginResponse.class);

            assertThat(login.status()).isEqualTo(LoginResponse.Status.AUTHENTICATED);
            TokenResponse result = login.tokens();
            assertThat(result.user().getId()).isNotNull();
            assertThat(result.user().getEmail()).isEqualTo(dto.email());

            assertThat(result.token()).isNotBlank();
            assertThat(result.refreshToken()).isNotBlank();

            assertThat(result.expToken()).isInTheFuture();
            assertThat(result.expRefreshToken()).isInTheFuture();
        }

        @Test
        @DisplayName("shows when the user logged in for the last time")
        void lastLogin() {
            TokenResponse user = createUserHTTP();
            OffsetDateTime before = OffsetDateTime.now();
            given().contentType(ContentType.JSON).body(new LoginUserDTO(user.user().getEmail(), PASSWORD))
                    .post(url + "/login").then().statusCode(200);

            UserDTO me = given().header("Authorization", "Bearer " + user.token()).get("/v1/user/me")
                    .then().statusCode(200)
                    .extract().jsonPath().getObject("data", UserDTO.class);

            assertThat(me.getLastLoginAt()).isBetween(before.minusSeconds(1), OffsetDateTime.now().plusSeconds(1));
            assertThat(me.getUpdatedAt()).isBefore(before);
        }

        @Test
        @DisplayName("Should fail login when user is not found (401)")
        void shouldFailUserNotFound() {
            LoginUserDTO dto = new LoginUserDTO(
                    "nonexistent.user." + UUID.randomUUID() + "@example.com",
                    PASSWORD
            );

            given()
                    .contentType(ContentType.JSON)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .body(dto)
                    .when()
                    .post(url + "/login")
                    .then()
                    .statusCode(401);
        }

        @Test
        @DisplayName("Should fail login with invalid password (401)")
        void shouldFailInvalidPassword() {
            TokenResponse tokenResponse = createUserHTTP();

            LoginUserDTO dto = new LoginUserDTO(
                    tokenResponse.user().getEmail(),
                    "wrong_password"
            );

            given()
                    .contentType(ContentType.JSON)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .body(dto)
                    .when()
                    .post(url + "/login")
                    .then()
                    .statusCode(401);
        }
    }

    @Nested
    @DisplayName("POST /v1/auth/register")
    class Create {

        @Test
        @DisplayName("gives the default role to the new user")
        void givesDefaultRole() {
            assertThat(createUserHTTP().roles()).containsExactly(SystemRoles.USER);
        }
    }

    @Test
    @DisplayName("does not register somebody with a weak password")
    void weakPassword() {
        String email = "weak." + UUID.randomUUID() + "@example.com";

        given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID())
                .body(new CreateUserDTO(email, null, null, "password1234"))
                .post(url + "/register")
                .then().statusCode(400)
                .body("code", equalTo("weak_password"))
                .body("errors.field", contains("password"));

        assertThat(userRepository.findByEmail(email)).isEmpty();
    }

    @Nested
    @DisplayName("POST /v1/auth/logout-all")
    public class LogoutAll {

        @Test
        @DisplayName("Should revoke all user sessions and tokens with success (200)")
        void shouldLogoutAllSuccess() {
            TokenResponse tokenResponse = createUserHTTP();

            given()
                    .contentType(ContentType.JSON)
                    .header("Authorization", "Bearer " + tokenResponse.token())
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .when()
                    .post(url + "/logout-all")
                    .then()
                    .statusCode(200);
        }

        @Test
        @DisplayName("Should fail when request is unauthorized without JWT (401)")
        void shouldFailUnauthorized() {
            given()
                    .contentType(ContentType.JSON)
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .when()
                    .post(url + "/logout-all")
                    .then()
                    .statusCode(401);
        }
    }

}
