package org.janus.modules.authentication.adapter.in.web;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.janus.support.SoftwareAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.Authenticator;
import java.text.ParseException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@DisplayName("POST /v1/auth/step-up")
class StepUpTest extends BaseTest {

    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        loggedInAnHourAgo(user);
    }

    private static RequestSpecification as(String token) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private ValidatableResponse stepUp(String password) {
        return as(user.token()).body(Map.of("password", password)).when().post("/v1/auth/step-up").then();
    }

    @Test
    @DisplayName("is what a sensitive change asks from who logged in a while ago (RFC 9470)")
    void asks() {
        as(user.token()).delete("/v1/user").then()
                .statusCode(401)
                .body("code", equalTo("insufficient_user_authentication"))
                .header("WWW-Authenticate", equalTo("Bearer realm=\"janus\", "
                        + "error=\"insufficient_user_authentication\", "
                        + "error_description=\"Confirm who you are before you do this\", max_age=\"600\""));

        as(user.token()).get("/v1/user/me").then().statusCode(200);
    }

    @Test
    @DisplayName("lets the user go on after they confirm who they are")
    void confirms() throws ParseException {
        String token = stepUp(PASSWORD).statusCode(200).extract().path("data.token");

        assertThat(claimsOf(token).getStringClaim("sid")).isEqualTo(claimsOf(user.token()).getStringClaim("sid"));
        assertThat(claimsOf(token).getLongClaim("auth_time"))
                .isCloseTo(Instant.now().getEpochSecond(), within(60L));
        as(user.token()).delete("/v1/user").then().statusCode(200);
    }

    private static JWTClaimsSet claimsOf(String token) throws ParseException {
        return SignedJWT.parse(token).getJWTClaimsSet();
    }

    @Test
    @DisplayName("does not let anybody guess the password")
    void wrongPassword() {
        for (int i = 0; i < 5; i++) {
            stepUp("wrong password").statusCode(403).body("code", equalTo("wrong_password"));
        }

        stepUp(PASSWORD).statusCode(429).header("Retry-After", notNullValue());
        as(user.token()).delete("/v1/user").then().statusCode(401);
    }

    private Map<String, Object> passkeyOptions() {
        return as(user.token()).post("/v1/auth/step-up/passkey/options").then().statusCode(200).extract().path("data");
    }

    private ValidatableResponse stepUp(Map<String, Object> credential) {
        return as(user.token()).body(credential).when().post("/v1/auth/step-up/passkey").then();
    }

    @Test
    @DisplayName("accepts a passkey of the user instead of the password and the code")
    void passkey() {
        stepUp(PASSWORD).statusCode(200);
        SoftwareAuthenticator phone = addPasskeyHTTP(user);
        loggedInAnHourAgo(user);
        Map<String, Object> options = passkeyOptions();
        assertThat(options.get("allowCredentials")).asInstanceOf(InstanceOfAssertFactories.LIST).hasSize(1);

        String token = stepUp(phone.get(options)).statusCode(200).extract().path("data.token");

        as(token).get("/v1/session/me").then()
                .body("data.authenticationMethods.flatten()", contains("pop", "mfa"));
        as(token).delete("/v1/user").then().statusCode(200);
    }

    @Test
    @DisplayName("does not accept the passkey of somebody else")
    void passkeyOfSomebodyElse() {
        SoftwareAuthenticator phone = addPasskeyHTTP(createUserHTTP());

        stepUp(phone.get(passkeyOptions())).statusCode(403).body("code", equalTo("unknown_passkey"));

        as(user.token()).delete("/v1/user").then().statusCode(401);
    }

    @Test
    @DisplayName("asks for the code too, from who has a second factor")
    void secondFactor() {
        stepUp(PASSWORD).statusCode(200);
        Authenticator app = addAuthenticatorHTTP(user);

        stepUp(PASSWORD).statusCode(403).body("code", equalTo("mfa_required"));

        String token = as(user.token())
                .body(Map.of("password", PASSWORD, "code", app.recoveryCodes().getFirst()))
                .when().post("/v1/auth/step-up").then().statusCode(200).extract().path("data.token");
        as(token).get("/v1/session/me").then()
                .body("data.authenticationMethods.flatten()", contains("pwd", "otp", "mfa"));
    }
}
