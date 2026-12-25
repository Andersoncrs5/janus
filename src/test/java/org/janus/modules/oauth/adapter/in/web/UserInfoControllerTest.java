package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;

@QuarkusTest
@Tag("integration")
@DisplayName("/oauth2/userinfo")
class UserInfoControllerTest extends BaseTest {

    private static final String PATH = "/oauth2/userinfo";

    private TokenResponse user;
    private RelyingParty shop;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        shop = new RelyingParty(register(OAuthClientSamples.webApp().isTrusted(true))).logIn(user);
    }

    private JsonPath tokens(String scopes) {
        return shop.exchange(shop.code(scopes)).statusCode(200).extract().jsonPath();
    }

    private static RequestSpecification with(String token) {
        return given().header("Authorization", "Bearer " + token);
    }

    @Test
    @DisplayName("tells an application who logged in")
    void tells() {
        String token = tokens("openid email").getString("access_token");

        Stream.of(
                with(token).when().get(PATH),
                with(token).when().post(PATH),
                given().formParam("access_token", token).when().post(PATH)
        ).forEach(answer -> answer.then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .header("Cache-Control", "no-store")
                .body("size()", equalTo(3))
                .body("sub", equalTo(user.user().getId().toString()))
                .body("email", equalTo(user.user().getEmail()))
                .body("email_verified", equalTo(false)));
    }

    @Test
    @DisplayName("says how to ask to who has no token")
    void withoutToken() {
        given().when().get(PATH).then()
                .statusCode(401)
                .header("WWW-Authenticate", "Bearer realm=\"janus\"")
                .body(emptyString());
    }

    @Test
    @DisplayName("takes no other token than the one that is for it")
    void otherTokens() {
        for (String token : List.of("abc", tokens("openid").getString("id_token"), user.token())) {
            with(token).when().get(PATH).then()
                    .statusCode(401)
                    .header("WWW-Authenticate",
                            startsWith("Bearer realm=\"janus\", error=\"invalid_token\", error_description=\""))
                    .body("error", equalTo("invalid_token"));
        }
    }

    @Test
    @DisplayName("needs the scope openid")
    void scope() {
        with(tokens("email").getString("access_token")).when().get(PATH).then()
                .statusCode(403)
                .header("WWW-Authenticate", allOf(
                        containsString("error=\"insufficient_scope\""), endsWith(", scope=\"openid\"")))
                .body("error", equalTo("insufficient_scope"));
    }

    @Test
    @DisplayName("takes the token in one way only")
    void twice() {
        String token = tokens("openid").getString("access_token");

        with(token).formParam("access_token", token).when().post(PATH).then()
                .statusCode(400)
                .body("error", equalTo("invalid_request"));
    }

    @Test
    @DisplayName("says nothing after the user logged out")
    void loggedOut() {
        String token = tokens("openid").getString("access_token");
        as(user).when().post("/v1/auth/logout-all").then().statusCode(200);

        with(token).when().get(PATH).then().statusCode(401).body("error", equalTo("invalid_token"));
    }
}
