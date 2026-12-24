package org.janus.modules.mfa.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.mfa.domain.totp.TotpSecret;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;

@QuarkusTest
@DisplayName("/v1/mfa")
class MfaControllerTest extends BaseTest {

    private static final String PATH = "/v1/mfa";

    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
    }

    private RequestSpecification asUser() {
        return as(user);
    }

    private static RequestSpecification as(TokenResponse caller) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + caller.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private TotpSecret enroll() {
        return new TotpSecret(asUser().body(Map.of("friendlyName", "phone"))
                .when().post(PATH + "/authenticator")
                .then().statusCode(200)
                .extract().path("data.secret"));
    }

    private ValidatableResponse confirm(String code) {
        return asUser().body(Map.of("code", code)).when().post(PATH + "/authenticator/confirm").then();
    }

    @Test
    @DisplayName("enables the app of the user after a code from it")
    void enables() {
        asUser().get(PATH).then().statusCode(200).body("data.enabled", equalTo(false));

        TotpSecret secret = enroll();
        asUser().get(PATH).then().body("data.enabled", equalTo(false));
        confirm(secret.codeAt(Instant.now())).statusCode(200).body("data.recoveryCodes", hasSize(10));

        asUser().get(PATH).then()
                .body("data.enabled", equalTo(true))
                .body("data.friendlyName", equalTo("phone"))
                .body("data.enabledAt", notNullValue())
                .body("data.recoveryCodesLeft", equalTo(10))
                .body("data.keySet()", hasSize(4));
        asUser().body("{}").when().post(PATH + "/authenticator").then()
                .statusCode(409).body("code", equalTo("mfa_already_enabled"));
    }

    @Test
    @DisplayName("gives the address that the app reads from a QR code")
    void uri() {
        asUser().body("{}").when().post(PATH + "/authenticator").then()
                .statusCode(200)
                .body("data.uri", allOf(
                        startsWith("otpauth://totp/Janus:"),
                        containsString(user.user().getEmail().replace("@", "%40")),
                        containsString("&issuer=Janus")));
    }

    @Test
    @DisplayName("refuses a wrong code, and too many of them")
    void wrongCodes() {
        TotpSecret secret = enroll();
        String oldCode = secret.codeAt(Instant.now().minusSeconds(600));

        for (int i = 0; i < 5; i++) {
            confirm(oldCode).statusCode(403).body("code", equalTo("invalid_code"));
        }

        confirm(secret.codeAt(Instant.now())).statusCode(429).header("Retry-After", notNullValue());
        asUser().get(PATH).then().body("data.enabled", equalTo(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "1234567", "abcdef"})
    @DisplayName("refuses what is not a code before anything else")
    void invalidCodes(String code) {
        confirm(code).statusCode(400).body("errors.field", contains("code"));
    }

    @Test
    @DisplayName("gives other recovery codes to who asks")
    void renewsRecoveryCodes() {
        asUser().post(PATH + "/recovery-codes").then().statusCode(409).body("code", equalTo("mfa_not_enabled"));
        List<String> first = confirm(enroll().codeAt(Instant.now())).extract().path("data.recoveryCodes");

        List<String> second = asUser().post(PATH + "/recovery-codes").then().statusCode(200)
                .extract().path("data.recoveryCodes");

        assertThat(second).hasSize(10).doesNotContainAnyElementsOf(first);
        asUser().get(PATH).then().body("data.recoveryCodesLeft", equalTo(10));
    }

    @Test
    @DisplayName("needs a login of a while ago to be confirmed before anything changes")
    void recentLogin() {
        confirm(enroll().codeAt(Instant.now())).statusCode(200);
        loggedInAnHourAgo(user);

        for (Response refused : List.of(
                asUser().body("{}").post(PATH + "/authenticator"),
                asUser().delete(PATH + "/authenticator"),
                asUser().post(PATH + "/recovery-codes"))) {
            refused.then().statusCode(401).body("code", equalTo("insufficient_user_authentication"));
        }
        asUser().get(PATH).then().statusCode(200).body("data.enabled", equalTo(true));
    }

    @Test
    @DisplayName("forgets the app, and then another one can be added")
    void disables() {
        confirm(enroll().codeAt(Instant.now())).statusCode(200);

        asUser().delete(PATH + "/authenticator").then().statusCode(200);

        asUser().get(PATH).then().body("data.enabled", equalTo(false));
        asUser().delete(PATH + "/authenticator").then().statusCode(404);
        confirm(enroll().codeAt(Instant.now())).statusCode(200);
    }

    @Test
    @DisplayName("lets an operator help who lost the phone")
    void reset() {
        String path = PATH + "/user/" + user.user().getId();
        TokenResponse operator = createOperatorHTTP("mfa:reset");
        as(operator).delete(path).then().statusCode(404);
        addAuthenticatorHTTP(user);

        asUser().delete(path).then().statusCode(403);
        as(operator).delete(path).then().statusCode(200);

        asUser().get(PATH).then()
                .body("data.enabled", equalTo(false))
                .body("data.recoveryCodesLeft", equalTo(0));
    }
}
