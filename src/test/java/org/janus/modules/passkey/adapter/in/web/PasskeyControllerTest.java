package org.janus.modules.passkey.adapter.in.web;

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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasLength;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@DisplayName("/v1/passkey")
class PasskeyControllerTest extends BaseTest {

    private static final String PATH = "/v1/passkey";

    private final SoftwareAuthenticator phone = new SoftwareAuthenticator("http://localhost:3000");
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
    }

    private static RequestSpecification as(TokenResponse caller) {
        return given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer " + caller.token())
                .header("Idempotency-Key", UUID.randomUUID());
    }

    private static Map<String, Object> options(TokenResponse caller) {
        return as(caller).post(PATH + "/options").then().statusCode(200).extract().path("data");
    }

    private static ValidatableResponse add(TokenResponse caller, String name, Map<String, Object> credential) {
        Map<String, Object> body = new HashMap<>(Map.of("credential", credential));
        body.put("name", name);
        return as(caller).body(body).when().post(PATH).then();
    }

    @Test
    @DisplayName("adds a passkey and shows it to its user")
    void adds() {
        as(user).get(PATH).then().statusCode(200).body("data.passkeys", empty());

        add(user, null, phone.create(options(user))).statusCode(201)
                .body("data.name", equalTo("Google Password Manager"))
                .body("data.credentialId", equalTo(phone.credentialId()));

        as(user).get(PATH).then()
                .body("data.relyingPartyId", equalTo("localhost"))
                .body("data.userHandle", hasLength(22))
                .body("data.passkeys", hasSize(1))
                .body("data.passkeys[0].aaguid", equalTo(SoftwareAuthenticator.AAGUID.toString()))
                .body("data.passkeys[0].transports", containsInAnyOrder("internal", "hybrid"))
                .body("data.passkeys[0].synced", equalTo(true))
                .body("data.passkeys[0].createdAt", notNullValue())
                .body("data.passkeys[0].lastUsedAt", nullValue())
                .body("data.passkeys[0].keySet()", not(hasItem("publicKey")));
        as(createUserHTTP()).get(PATH).then().body("data.passkeys", empty());
    }

    @Test
    @DisplayName("tells the browser which passkeys the user already has")
    void excludes() {
        add(user, "phone", phone.create(options(user))).statusCode(201);

        as(user).post(PATH + "/options").then()
                .statusCode(200)
                .body("data.excludeCredentials.id", contains(phone.credentialId()));
    }

    @Test
    @DisplayName("accepts each answer once, and only from who was asked")
    void onlyOnce() {
        Map<String, Object> answer = phone.create(options(user));

        add(createUserHTTP(), "stolen", answer).statusCode(400).body("code", equalTo("invalid_challenge"));
        add(user, "phone", answer).statusCode(201);
        add(user, "phone", answer).statusCode(400).body("code", equalTo("invalid_challenge"));
    }

    @Test
    @DisplayName("refuses the answer of a page of another site")
    void phishing() {
        SoftwareAuthenticator deceived = new SoftwareAuthenticator("http://localhost.evil.com");

        add(user, "phone", deceived.create(options(user))).statusCode(400).body("code", equalTo("invalid_passkey"));
    }

    @Test
    @DisplayName("does not add the same passkey to two users")
    void existing() {
        add(user, "phone", phone.create(options(user))).statusCode(201);
        TokenResponse other = createUserHTTP();

        add(other, "phone", phone.create(options(other))).statusCode(409).body("code", equalTo("passkey_exists"));
    }

    @Test
    @DisplayName("lets only its user rename and remove a passkey")
    void manages() {
        String path = PATH + "/" + add(user, "phone", phone.create(options(user))).extract().path("data.id");
        TokenResponse other = createUserHTTP();

        as(other).body(Map.of("name", "stolen")).patch(path).then().statusCode(404);
        as(user).body(Map.of("name", " ")).patch(path).then().statusCode(400);
        as(user).body(Map.of("name", "Old phone")).patch(path).then()
                .statusCode(200).body("data.name", equalTo("Old phone"));

        as(other).delete(path).then().statusCode(404);
        as(user).delete(path).then().statusCode(200);
        as(user).get(PATH).then().body("data.passkeys", empty());
        add(user, "phone", phone.create(options(user))).statusCode(201);
    }

    @Test
    @DisplayName("lets operators see the passkeys of a user, and remove the one of a device that was lost")
    void operators() {
        String path = PATH + "/user/" + user.user().getId();
        String id = add(user, "phone", phone.create(options(user))).extract().path("data.id");
        TokenResponse operator = createOperatorHTTP("passkeys:read", "passkeys:revoke");

        as(user).get(path).then().statusCode(403);
        as(user).delete(path + "/" + id).then().statusCode(403);
        as(operator).get(path).then().statusCode(200).body("data.passkeys.name", contains("phone"));
        as(operator).get(PATH + "/user/" + UUID.randomUUID()).then().statusCode(404);

        as(operator).delete(path + "/" + id).then().statusCode(200);
        as(operator).delete(path + "/" + id).then().statusCode(404);
        as(operator).get(path).then().body("data.passkeys", empty());
    }

    @Test
    @DisplayName("says which fields are missing")
    void invalid() {
        as(user).body(Map.of("name", "x".repeat(101), "credential", Map.of("response", Map.of()))).post(PATH).then()
                .statusCode(400)
                .body("errors.field", containsInAnyOrder(
                        "name", "credential.response.clientDataJSON", "credential.response.attestationObject"));
    }
}
