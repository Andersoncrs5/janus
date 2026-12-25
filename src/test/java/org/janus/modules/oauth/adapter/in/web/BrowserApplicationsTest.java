package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.Headers;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;

@QuarkusTest
@Tag("integration")
@DisplayName("Applications that run in a browser")
class BrowserApplicationsTest extends BaseTest {

    private static final String SITE = "https://app.example.com";

    @ParameterizedTest
    @ValueSource(strings = {"/oauth2/token", "/oauth2/revoke", "/oauth2/userinfo",
            "/.well-known/openid-configuration", "/.well-known/oauth-authorization-server", "/.well-known/jwks.json"})
    @DisplayName("may use what they need from any site, but never with the cookies of the user")
    void preflight(String path) {
        given().header("Origin", SITE)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type")
                .when().options(path).then()
                .statusCode(204)
                .header("Access-Control-Allow-Origin", "*")
                .header("Access-Control-Allow-Methods", "GET, POST")
                .header("Access-Control-Allow-Headers", startsWith("Authorization, Content-Type"))
                .header("Access-Control-Max-Age", "3600")
                .header("Access-Control-Allow-Credentials", nullValue());
    }

    @Test
    @DisplayName("read the answers, also the ones that say what is wrong")
    void answers() {
        given().header("Origin", SITE).when().get("/.well-known/openid-configuration").then()
                .statusCode(200).header("Access-Control-Allow-Origin", "*");
        given().header("Origin", SITE).formParam("grant_type", "authorization_code")
                .when().post("/oauth2/token").then()
                .statusCode(401).header("Access-Control-Allow-Origin", "*");
        given().header("Origin", SITE).header("Authorization", "Bearer abc")
                .when().get("/oauth2/userinfo").then()
                .statusCode(401)
                .header("Access-Control-Allow-Origin", "*")
                .header("Access-Control-Expose-Headers", "RateLimit, RateLimit-Policy, Retry-After, WWW-Authenticate");
    }

    @Test
    @DisplayName("get the same answers as others on the site that uses the API")
    void frontEnd() {
        Headers headers = given().header("Origin", "http://localhost:3000")
                .when().get("/.well-known/jwks.json").then().statusCode(200).extract().headers();

        assertThat(headers.getValues("Access-Control-Allow-Origin")).containsExactly("*");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/oauth2/authorize", "/oauth2/logout", "/oauth2/introspect", "/login"})
    @DisplayName("learn nothing from what is only for browsers with a user, or for servers: ")
    void nothingElse(String path) {
        given().redirects().follow(false).header("Origin", SITE).when().get(path).then()
                .header("Access-Control-Allow-Origin", nullValue());
    }

    @Test
    @DisplayName("have to say from where they come")
    void withoutOrigin() {
        given().when().get("/.well-known/jwks.json").then()
                .statusCode(200).header("Access-Control-Allow-Origin", nullValue());
    }
}
