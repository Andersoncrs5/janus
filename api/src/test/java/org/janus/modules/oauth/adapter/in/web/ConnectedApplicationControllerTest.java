package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
@Tag("integration")
@DisplayName("/v1/connected-application")
class ConnectedApplicationControllerTest extends BaseTest {

    private static final String PATH = "/v1/connected-application";

    private TokenResponse user;
    private RelyingParty shop;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        shop = new RelyingParty(register(OAuthClientSamples.webApp().name("Shop").isTrusted(true)
                .scopes(Set.of("openid", "offline_access")))).logIn(user);
    }

    @Test
    @DisplayName("shows a user the applications that use the account, and lets them take that away")
    void ofUser() {
        as(user).when().get(PATH).then().statusCode(200).body("data", empty());
        JsonPath tokens = shop.tokens("openid offline_access");

        as(user).when().get(PATH).then().statusCode(200)
                .body("data", hasSize(1))
                .body("data[0].id", equalTo(shop.id().toString()))
                .body("data[0].name", equalTo("Shop"))
                .body("data[0].scopes", containsInAnyOrder("openid", "offline_access"))
                .body("data[0].isOffline", equalTo(true))
                .body("data[0].lastUsedAt", notNullValue());

        String path = PATH + "/" + shop.id();
        as(createUserHTTP()).when().delete(path).then().statusCode(404);
        as(user).when().delete(path).then().statusCode(200);
        as(user).when().delete(path).then().statusCode(404);

        as(user).when().get(PATH).then().body("data", empty());
        shop.refresh(tokens.getString("refresh_token")).statusCode(400).body("error", equalTo("invalid_grant"));
    }

    @Test
    @DisplayName("lets operators see the applications of a user, and take the access away")
    void operators() {
        shop.tokens("openid");
        String path = PATH + "/user/" + user.user().getId();
        TokenResponse operator =
                createOperatorHTTP("connected-applications:read", "connected-applications:revoke");

        as(user).when().get(path).then().statusCode(403);
        as(user).when().delete(path + "/" + shop.id()).then().statusCode(403);
        as(operator).when().get(PATH + "/user/" + UUID.randomUUID()).then().statusCode(404);
        as(operator).when().get(path).then().statusCode(200).body("data.name", contains("Shop"));

        as(operator).when().delete(path + "/" + shop.id()).then().statusCode(200);

        as(operator).when().get(path).then().statusCode(200).body("data", empty());
    }
}
