package org.janus.modules.authentication.adapter.in.web;

import com.nimbusds.jwt.SignedJWT;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.janus.support.SoftwareAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.text.ParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@DisplayName("/v1/auth/passkey")
class PasskeyLoginTest extends BaseTest {

    private static final String PATH = "/v1/auth/passkey";

    private TokenResponse user;
    private SoftwareAuthenticator phone;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        phone = addPasskeyHTTP(user);
    }

    private static Map<String, Object> options() {
        return given().contentType(ContentType.JSON).when().post(PATH + "/options")
                .then().statusCode(200)
                .body("data.allowCredentials", empty())
                .extract().path("data");
    }

    private static ValidatableResponse login(Map<String, Object> credential) {
        return given().contentType(ContentType.JSON).body(credential).when().post(PATH).then();
    }

    private static RequestSpecification as(TokenResponse caller) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + caller.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    @Test
    @DisplayName("logs in without an e-mail, a password or the code of who has a second factor")
    void logsIn() throws ParseException {
        addAuthenticatorHTTP(user);

        LoginResponse login = login(phone.get(options()))
                .statusCode(200)
                .extract().jsonPath().getObject("data", LoginResponse.class);

        assertThat(login.status()).isEqualTo(LoginResponse.Status.AUTHENTICATED);
        assertThat(login.tokens().user().getId()).isEqualTo(user.user().getId());
        assertThat(SignedJWT.parse(login.tokens().token()).getJWTClaimsSet())
                .returns(List.of("pop", "mfa"), claims -> claims.getClaim("amr"))
                .returns("urn:janus:acr:2fa", claims -> claims.getClaim("acr"));
        as(login.tokens()).get("/v1/passkey").then()
                .statusCode(200)
                .body("data.passkeys[0].lastUsedAt", notNullValue());
    }

    @Test
    @DisplayName("accepts each answer once")
    void onlyOnce() {
        Map<String, Object> answer = phone.get(options());

        login(answer).statusCode(200);
        login(answer).statusCode(401).body("code", equalTo("invalid_challenge"));
    }

    @Test
    @DisplayName("refuses who does not have the key")
    void stranger() {
        SoftwareAuthenticator other = new SoftwareAuthenticator("http://localhost:3000");
        other.create(as(createUserHTTP()).post("/v1/passkey/options").path("data"));

        login(other.get(options())).statusCode(401).body("code", equalTo("unknown_passkey"));

        Map<String, Object> stolen = new HashMap<>(other.get(options()));
        stolen.put("id", phone.credentialId());
        login(stolen).statusCode(401).body("code", equalTo("invalid_passkey"));
    }

    @Test
    @DisplayName("does not accept a passkey that the user removed")
    void removed() {
        String id = as(user).get("/v1/passkey").path("data.passkeys[0].id");
        as(user).delete("/v1/passkey/" + id).then().statusCode(200);

        login(phone.get(options())).statusCode(401).body("code", equalTo("unknown_passkey"));
    }

    @Test
    @DisplayName("tells who has the key that the account is not active, and nothing after it is deleted")
    void inactive() {
        UUID id = user.user().getId();
        TokenResponse operator = createOperatorHTTP("users:update", "users:delete");

        as(operator).post("/v1/user/" + id + "/deactivate").then().statusCode(200);
        login(phone.get(options())).statusCode(403).body("code", equalTo("account_not_active"));

        as(operator).delete("/v1/user/" + id).then().statusCode(200);
        login(phone.get(options())).statusCode(401).body("code", equalTo("unknown_passkey"));
    }

    @Test
    @DisplayName("says which fields are missing")
    void invalid() {
        login(Map.of("id", "", "response", Map.of("clientDataJSON", "x"))).statusCode(400)
                .body("errors.field", containsInAnyOrder("id", "response.authenticatorData", "response.signature",
                        "response.userHandle"));
    }
}
