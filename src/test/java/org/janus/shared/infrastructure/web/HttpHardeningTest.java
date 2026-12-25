package org.janus.shared.infrastructure.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.stringContainsInOrder;

@QuarkusTest
@Tag("integration")
@DisplayName("Every answer")
class HttpHardeningTest extends BaseTest {

    private static final String FRONT_END = "http://localhost:3000";

    @ParameterizedTest
    @ValueSource(strings = {"/v1/user/me", "/v1/nowhere", "/.well-known/jwks.json"})
    @DisplayName("tells browsers to do nothing with it but read it")
    void securityHeaders(String path) {
        given().when().get(path).then()
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Frame-Options", "DENY")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'")
                .header("Referrer-Policy", "no-referrer")
                .header("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
    }

    @Test
    @DisplayName("leaves the tools of the developers alone")
    void developerTools() {
        given().when().get("/q/swagger-ui/")
                .then().statusCode(200).header("Content-Security-Policy", nullValue());
    }

    @Test
    @DisplayName("of the API stays out of the caches, and the public keys do not")
    void caches() {
        TokenResponse user = createUserHTTP();

        given().header("Authorization", "Bearer " + user.token())
                .when().get("/v1/user/me")
                .then().statusCode(200).header("Cache-Control", "no-store");
        given().when().get("/v1/user/me")
                .then().statusCode(401).header("Cache-Control", "no-store");
        given().when().get("/.well-known/jwks.json")
                .then().statusCode(200).header("Cache-Control", "public, max-age=600");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/role/exists/name?name=a%00b", "/oauth2/authorize?client_id=%00"})
    @DisplayName("says that a text is impossible when the database cannot keep it: ")
    void impossibleText(String path) {
        given().auth().oauth2(loginMasterHTTP().token()).urlEncodingEnabled(false).get(path).then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("detail", equalTo("The request has a character that no text has"));
    }

    @Test
    @DisplayName("refuses a body that is larger than any request of the API")
    void largeBody() {
        given().contentType(ContentType.JSON)
                .body(Map.of("email", "a".repeat(1_100_000), "password", "irrelevant"))
                .when().post("/v1/auth/login")
                .then().statusCode(413);
    }

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "PATCH", "DELETE"})
    @DisplayName("lets the front end use every method of the API, without cookies")
    void preflight(String method) {
        given().header("Origin", FRONT_END)
                .header("Access-Control-Request-Method", method)
                .header("Access-Control-Request-Headers", "authorization,content-type,idempotency-key,x-device-token")
                .when().options("/v1/user")
                .then().statusCode(200)
                .header("Access-Control-Allow-Origin", FRONT_END)
                .header("Access-Control-Allow-Methods", containsString(method))
                .header("Access-Control-Allow-Headers", stringContainsInOrder(
                        "Authorization", "Content-Type", "Idempotency-Key", "X-Device-Token", "X-Device-Fingerprint"))
                .header("Access-Control-Allow-Credentials", "false")
                .header("Access-Control-Max-Age", "3600");
    }

    @Test
    @DisplayName("does not let a page send the key of a program, which would not be a secret there")
    void apiKeyInAPage() {
        given().header("Origin", FRONT_END)
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "x-api-key")
                .when().options("/v1/user")
                .then().statusCode(200)
                .header("Access-Control-Allow-Headers", not(containsStringIgnoringCase("x-api-key")));
    }

    @Test
    @DisplayName("lets the front end read when to try again")
    void exposedHeaders() {
        given().header("Origin", FRONT_END)
                .when().get("/v1/user/me")
                .then().statusCode(401)
                .header("Access-Control-Allow-Origin", FRONT_END)
                .header("Access-Control-Expose-Headers", allOf(
                        containsString("Retry-After"), containsString("WWW-Authenticate")))
                .header("Vary", containsStringIgnoringCase("origin"));
    }

    @Test
    @DisplayName("is not for the pages of other sites")
    void otherOrigins() {
        given().header("Origin", "https://evil.example")
                .header("Access-Control-Request-Method", "GET")
                .when().options("/v1/user")
                .then().statusCode(403).header("Access-Control-Allow-Origin", nullValue());
        given().header("Origin", "https://evil.example")
                .when().get("/v1/user/me")
                .then().statusCode(403).header("Access-Control-Allow-Origin", nullValue());
    }

    @Test
    @DisplayName("is for the pages of this site, also behind a proxy that uses another address")
    void ownPages() {
        given().header("Origin", "http://localhost:8081").header("Host", "janus:8080")
                .when().get("/v1/user/me")
                .then().statusCode(401);
    }
}
