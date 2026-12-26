package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("A login with a second factor")
class SecondFactorLoginTest extends BaseTest {

    private TokenResponse user;
    private Authenticator app;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        app = addAuthenticatorHTTP(user);
    }

    private static RequestSpecification json() {
        return given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID());
    }

    private ValidatableResponse password() {
        return json().body(new LoginUserDTO(user.user().getEmail(), PASSWORD)).when().post("/v1/auth/login").then();
    }

    private String mfaToken() {
        return password().statusCode(200).extract().path("data.mfaToken");
    }

    private ValidatableResponse code(String mfaToken, String code) {
        return json().body(Map.of("mfaToken", mfaToken, "code", code)).when().post("/v1/auth/login/mfa").then();
    }

    @Test
    @DisplayName("says what is missing after the password, and gives no token of a session")
    void asks() {
        password().statusCode(200)
                .body("data.status", equalTo("MFA_REQUIRED"))
                .body("data.expMfaToken", notNullValue())
                .body("data.keySet()", containsInAnyOrder("status", "mfaToken", "expMfaToken"));
    }

    @Test
    @DisplayName("opens a session with the code of the app")
    void logsIn() {
        String token = code(mfaToken(), app.secret().codeAt(Instant.now().plusSeconds(30)))
                .statusCode(200)
                .body("data.refreshToken", notNullValue())
                .extract().path("data.token");

        json().header("Authorization", "Bearer " + token).get("/v1/session/me").then()
                .statusCode(200)
                .body("data.find { it.current }.authenticationMethods", contains("pwd", "otp", "mfa"));
    }

    @Test
    @DisplayName("accepts each recovery code once")
    void recoveryCode() {
        String recoveryCode = app.recoveryCodes().getFirst();

        String token = code(mfaToken(), recoveryCode.toLowerCase()).statusCode(200).extract().path("data.token");

        json().header("Authorization", "Bearer " + token).get("/v1/mfa").then()
                .body("data.recoveryCodesLeft", equalTo(9));
        code(mfaToken(), recoveryCode).statusCode(403).body("code", equalTo("invalid_code"));
    }

    @Test
    @DisplayName("is completed once")
    void onlyOnce() {
        String mfaToken = mfaToken();

        code(mfaToken, app.recoveryCodes().get(0)).statusCode(200);

        code(mfaToken, app.recoveryCodes().get(1)).statusCode(401).body("code", equalTo("invalid_mfa_token"));
    }

    @Test
    @DisplayName("does not let anybody guess the code, not even with another login")
    void guessing() {
        for (int i = 0; i < 5; i++) {
            code(mfaToken(), "ABCD-EFGH-2345-67QR").statusCode(403).body("code", equalTo("invalid_code"));
        }

        code(mfaToken(), app.recoveryCodes().getFirst()).statusCode(429).header("Retry-After", notNullValue());
    }

    @Test
    @DisplayName("does not go on after the password changes")
    void changedPassword() {
        String mfaToken = mfaToken();
        json().header("Authorization", "Bearer " + loginMasterHTTP().token())
                .body(Map.of("password", "another horse and battery"))
                .when().put("/v1/user/" + user.user().getId() + "/password").then().statusCode(200);

        code(mfaToken, app.recoveryCodes().getFirst()).statusCode(401).body("code", equalTo("invalid_mfa_token"));
    }

    @Test
    @DisplayName("is recorded step by step")
    void recorded() {
        code(mfaToken(), app.recoveryCodes().getFirst()).statusCode(200);

        assertThat(loginAttemptRepository.findAll())
                .filteredOn(attempt -> user.user().getId().equals(attempt.getUserId()))
                .extracting(LoginAttemptEntity::getSuccess, LoginAttemptEntity::getFailureReason)
                .containsExactlyInAnyOrder(tuple(false, "mfa_required"), tuple(true, null));
    }
}
