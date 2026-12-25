package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;

@QuarkusTest
@Tag("integration")
@DisplayName("POST /oauth2/introspect")
class TokenIntrospectionTest extends BaseTest {

    private TokenResponse user;
    private RelyingParty api;
    private RelyingParty shop;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        api = new RelyingParty(register(OAuthClientSamples.service()));
        shop = new RelyingParty(register(OAuthClientSamples.webApp().isTrusted(true)
                .audiences(List.of(api.clientId())))).logIn(user);
    }

    private static ValidatableResponse introspect(RelyingParty who, String token) {
        return who.post("/oauth2/introspect", Map.of("token", token));
    }

    private static void assertNotActive(RelyingParty who, String token) {
        introspect(who, token).statusCode(200).body("$", equalTo(Map.of("active", false)));
    }

    @Test
    @DisplayName("tells an API whether a token is still good, and what it says")
    void tellsTheApi() {
        String token = shop.tokens("openid email").getString("access_token");

        introspect(api, token).statusCode(200)
                .contentType(ContentType.JSON)
                .header("Cache-Control", "no-store")
                .body("active", equalTo(true))
                .body("iss", equalTo("http://localhost:8081"))
                .body("sub", equalTo(user.user().getId().toString()))
                .body("client_id", equalTo(shop.clientId()))
                .body("aud", hasItem(api.clientId()))
                .body("scope", equalTo("email openid"))
                .body("token_type", equalTo("Bearer"))
                .body("exp", greaterThan(0))
                .body("acr", equalTo("urn:janus:acr:1fa"));

        as(user).when().post("/v1/auth/logout-all").then().statusCode(200);
        assertNotActive(api, token);
    }

    @Test
    @DisplayName("tells an application about its own tokens, and nobody else")
    void tellsTheApplication() {
        JsonPath tokens = shop.tokens("openid");
        RelyingParty another = new RelyingParty(register(OAuthClientSamples.webApp()));

        for (String token : List.of(tokens.getString("access_token"), tokens.getString("refresh_token"))) {
            introspect(shop, token).body("active", equalTo(true));
            assertNotActive(another, token);
        }
        assertNotActive(api, tokens.getString("refresh_token"));

        shop.refresh(tokens.getString("refresh_token")).statusCode(200);
        assertNotActive(shop, tokens.getString("refresh_token"));
    }

    @Test
    @DisplayName("knows the tokens of applications for themselves, until their secret goes away")
    void ofApplication() {
        Application payroll = register(OAuthClientSamples.service("users:read").audiences(List.of(api.clientId())));
        String token = tokenOf(payroll);

        introspect(api, token).statusCode(200)
                .body("active", equalTo(true))
                .body("sub", equalTo(payroll.client().getClientId()))
                .body("scope", equalTo("users:read"));

        removeSecretsOf(payroll);
        assertNotActive(api, token);
    }

    private void removeSecretsOf(Application application) {
        String path = "/v1/oauth-client/" + application.client().getId() + "/secret/";
        TokenResponse master = loginMasterHTTP();
        String id = as(master).when().get(path).then().statusCode(200).extract().path("data[0].id");
        as(master).when().delete(path + id).then().statusCode(200);
    }

    @Test
    @DisplayName("knows nothing of the tokens of people who use Janus itself, nor of a text that is no token")
    void others() {
        assertNotActive(api, user.token());
        assertNotActive(api, "nonsense");
    }

    @Test
    @DisplayName("is only for applications that prove who they are")
    void publicApplication() {
        introspect(new RelyingParty(register(OAuthClientSamples.mobileApp())), "token")
                .statusCode(401).body("error", equalTo("invalid_client"));
        api.post("/oauth2/introspect", Map.of()).statusCode(400).body("error", equalTo("invalid_request"));
    }
}
