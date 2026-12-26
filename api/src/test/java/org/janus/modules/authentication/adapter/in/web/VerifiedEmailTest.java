package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.support.BaseTest;
import org.janus.support.StrictProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@TestProfile(StrictProfile.class)
@Tag("integration")
@DisplayName("When only who confirmed the e-mail may log in")
class VerifiedEmailTest extends BaseTest {

    private static ValidatableResponse post(String path, Object body) {
        return given()
                .contentType(ContentType.JSON)
                .header("X-Forwarded-For", anyAddress())
                .header("Idempotency-Key", UUID.randomUUID())
                .body(body)
                .when().post(path).then();
    }

    @Test
    @DisplayName("a new user gets no session until they use the link")
    void newUser() {
        String email = "ana." + UUID.randomUUID() + "@example.org";

        post("/v1/auth/register", new CreateUserDTO(email, "ana-" + UUID.randomUUID(), "Ana", PASSWORD))
                .statusCode(201)
                .body("data.status", equalTo("EMAIL_NOT_VERIFIED"))
                .body("data.token", nullValue());
        post("/v1/auth/login", new LoginUserDTO(email, PASSWORD))
                .statusCode(403)
                .body("code", equalTo("email_not_verified"));
        post("/v1/auth/login", new LoginUserDTO(email, "wrong password"))
                .statusCode(401)
                .body("code", equalTo("invalid_credentials"));

        post("/v1/auth/email-verification/complete", Map.of("token", tokenIn(lastMailTo(email, "Confirm your e-mail"))))
                .statusCode(200);

        post("/v1/auth/login", new LoginUserDTO(email, PASSWORD))
                .statusCode(200)
                .body("data.status", equalTo("AUTHENTICATED"));
    }

    @Test
    @DisplayName("the first user, who comes from the settings, logs in")
    void firstUser() {
        assertThat(loginMasterHTTP().user().getIsEmailVerified()).isTrue();
    }
}
