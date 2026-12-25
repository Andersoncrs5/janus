package org.janus.modules.oauth.adapter.in.web;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Application;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.text.ParseException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("The code of a login")
class AuthorizationCodeTest extends BaseTest {

    private static final String API = "https://api.example.org";

    @Inject
    UserGrantRepository grants;

    private RelyingParty shop;
    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
        shop = new RelyingParty(register(OAuthClientSamples.webApp()
                .isTrusted(true)
                .scopes(Set.of("openid", "email", "roles", "users:read"))
                .audiences(List.of(API)))).logIn(user);
    }

    private static JWTClaimsSet claimsOf(String token) throws ParseException {
        return SignedJWT.parse(token).getJWTClaimsSet();
    }

    @Test
    @DisplayName("gives a token for the API that says who logged in, and what the application may do there")
    void gives() throws Exception {
        String token = shop.exchange(shop.code("openid roles users:read"))
                .statusCode(200)
                .header("Cache-Control", "no-store")
                .body("token_type", equalTo("Bearer"))
                .body("expires_in", equalTo(900))
                .body("scope", equalTo("openid roles"))
                .extract().path("access_token");

        assertThat(claimsOf(token))
                .returns(user.user().getId().toString(), JWTClaimsSet::getSubject)
                .returns(List.of(API, "http://localhost:8081"), JWTClaimsSet::getAudience)
                .returns("openid roles", claims -> claims.getClaim("scope"))
                .returns(List.of("user"), claims -> claims.getClaim("roles"))
                .returns(List.of("pwd"), claims -> claims.getClaim("amr"));
        request().header("Authorization", "Bearer " + token).when().get("/v1/user/me").then().statusCode(401);
    }

    @Test
    @DisplayName("gives an ID token that tells the application who logged in, as it asked")
    void idToken() throws Exception {
        JsonPath tokens = shop.exchange(shop.code("openid email")).statusCode(200).extract().jsonPath();

        SignedJWT idToken = SignedJWT.parse(tokens.getString("id_token"));
        assertThat(idToken.getHeader().getType().getType()).isEqualTo("JWT");
        assertThat(idToken.getJWTClaimsSet())
                .returns("http://localhost:8081", JWTClaimsSet::getIssuer)
                .returns(List.of(shop.clientId()), JWTClaimsSet::getAudience)
                .returns(user.user().getId().toString(), JWTClaimsSet::getSubject)
                .returns("n-0S6", claims -> claims.getClaim("nonce"))
                .returns(user.user().getEmail(), claims -> claims.getClaim("email"))
                .returns(false, claims -> claims.getClaim("email_verified"))
                .returns(claimsOf(tokens.getString("access_token")).getClaim("sid"), claims -> claims.getClaim("sid"));
        as(tokens.getString("id_token")).when().get("/v1/user/me").then().statusCode(401);
    }

    @Test
    @DisplayName("works once: who shows it again ends the tokens that it gave")
    void works() throws Exception {
        String code = shop.code("openid");
        String token = shop.exchange(code).statusCode(200).extract().path("access_token");
        UUID grant = UUID.fromString(claimsOf(token).getStringClaim("grant_id"));
        assertThat(grants.findActive(grant, OffsetDateTime.now())).isPresent();

        shop.exchange(code).statusCode(400).body("error", equalTo("invalid_grant"));

        assertThat(grants.findActive(grant, OffsetDateTime.now())).isEmpty();
    }

    @Test
    @DisplayName("is worth nothing after somebody tried it without what only the application knows")
    void stolen() {
        String code = shop.code("openid");

        shop.token(Map.of("grant_type", "authorization_code", "code", code,
                        "redirect_uri", "https://app.example.com/callback", "code_verifier", "b".repeat(43)))
                .statusCode(400).body("error", equalTo("invalid_grant"));

        shop.exchange(code).statusCode(400).body("error", equalTo("invalid_grant"));
    }

    @Test
    @DisplayName("gives nothing after the user logged out")
    void loggedOut() {
        String code = shop.code("openid");
        as(user).when().post("/v1/auth/logout-all").then().statusCode(200);

        shop.exchange(code).statusCode(400).body("error", equalTo("invalid_grant"));
    }

    @Test
    @DisplayName("is enough for an application that cannot keep a secret")
    void publicApplication() {
        RelyingParty app = new RelyingParty(new Application(
                register(OAuthClientSamples.webApp().type(ClientType.PUBLIC).isTrusted(true)).client(), null))
                .logIn(user);

        app.exchange(app.code("openid")).statusCode(200);
    }
}
