package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import jakarta.ws.rs.core.Application;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("POST /oauth2/revoke")
class TokenRevocationTest extends BaseTest {

    private TokenResponse user;
    private RelyingParty shop;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        shop = shop();
    }

    private RelyingParty shop() {
        return new RelyingParty(register(OAuthClientSamples.webApp().isTrusted(true))).logIn(user);
    }

    private static ValidatableResponse revoke(RelyingParty application, String token) {
        return application.post("/oauth2/revoke", Map.of("token", token));
    }

    @ParameterizedTest
    @ValueSource(strings = {"access_token", "refresh_token"})
    @DisplayName("ends the login of the application, and leaves the one of Janus")
    void revokes(String token) {
        JsonPath tokens = shop.tokens("openid");

        revoke(shop, tokens.getString(token))
                .statusCode(200)
                .header("Cache-Control", "no-store")
                .header("Content-Type", nullValue())
                .body(emptyString());

        shop.refresh(tokens.getString("refresh_token")).statusCode(400).body("error", equalTo("invalid_grant"));
        RelyingParty.userInfo(tokens).statusCode(401);
        revoke(shop, tokens.getString(token)).statusCode(200);
        assertThat(shop.tokens("openid").getString("access_token")).isNotNull();
        as(loginMasterHTTP()).when()
                .get("/v1/audit-log?event=user.application-closed&subject=" + user.user().getId())
                .then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].actorType", equalTo("APPLICATION"))
                .body("content[0].data.clientId", equalTo(shop.clientId()));
    }

    @Test
    @DisplayName("does nothing to the tokens of another application")
    void ofAnother() {
        JsonPath tokens = shop.tokens("openid");

        revoke(shop(), tokens.getString("refresh_token")).statusCode(400).body("error", equalTo("invalid_grant"));

        RelyingParty.userInfo(tokens).statusCode(200);
    }

    @Test
    @DisplayName("takes a text that is no token for one that ended already")
    void unknown() {
        revoke(shop, "nonsense").statusCode(200);
        revoke(shop, user.token()).statusCode(200);

        as(user).when().get("/v1/user/me").then().statusCode(200);
    }

    @Test
    @DisplayName("needs to know which application asks, and for which token")
    void wrongRequests() {
        shop.post("/oauth2/revoke", Map.of()).statusCode(400).body("error", equalTo("invalid_request"));
        given().formParam("token", "token").when().post("/oauth2/revoke").then()
                .statusCode(401)
                .header("WWW-Authenticate", "Basic realm=\"janus\"")
                .body("error", equalTo("invalid_client"));
    }

    @Test
    @DisplayName("cannot end the token of an application for itself")
    void ofApplication() {
        Application service = register(OAuthClientSamples.service("users:read"));

        revoke(new RelyingParty(service), tokenOf(service)).statusCode(400)
                .body("error", equalTo("unsupported_token_type"));
    }
}
