package org.janus.modules.oauth.adapter.in.web;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.text.ParseException;
import java.util.Map;
import java.util.Set;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;

@QuarkusTest
@DisplayName("An application that goes on after the login")
class OfflineAccessTest extends BaseTest {

    @Inject
    DataSource dataSource;

    private TokenResponse user;

    @BeforeEach
    void setUp() {
        user = createUserHTTP();
    }

    private RelyingParty shop() {
        return new RelyingParty(register(OAuthClientSamples.webApp().isTrusted(true)
                .scopes(Set.of("openid", "email", "offline_access")))).logIn(user);
    }

    private static ValidatableResponse refresh(RelyingParty shop, String refreshToken) {
        return shop.token(Map.of("grant_type", "refresh_token", "refresh_token", refreshToken));
    }

    private static JsonPath tokensOf(ValidatableResponse answer) {
        return answer.statusCode(200).extract().jsonPath();
    }

    private static ValidatableResponse userInfo(JsonPath tokens) {
        return given().header("Authorization", "Bearer " + tokens.getString("access_token"))
                .when().get("/oauth2/userinfo").then();
    }

    /**
     * Makes it look as if the token was used a minute ago.
     */
    private void age(String refreshToken) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement update = connection.prepareStatement("UPDATE oauth_refresh_tokens"
                     + " SET used_at = used_at - INTERVAL '1 minute' WHERE token_hash = ?")) {
            update.setString(1, SecretTokens.hash(refreshToken));
            assertThat(update.executeUpdate()).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("changes each refresh token for new tokens of the same login")
    void refreshes() throws ParseException {
        RelyingParty shop = shop();
        JsonPath login = tokensOf(shop.exchange(shop.code("openid email")));

        JsonPath next = tokensOf(refresh(shop, login.getString("refresh_token")));

        assertThat(next.getString("refresh_token")).isNotEqualTo(login.getString("refresh_token"));
        JWTClaimsSet before = SignedJWT.parse(login.getString("id_token")).getJWTClaimsSet();
        assertThat(SignedJWT.parse(next.getString("id_token")).getJWTClaimsSet())
                .returns(before.getSubject(), JWTClaimsSet::getSubject)
                .returns(before.getClaim("sid"), claims -> claims.getClaim("sid"))
                .returns(before.getClaim("auth_time"), claims -> claims.getClaim("auth_time"))
                .returns(null, claims -> claims.getClaim("nonce"));
        userInfo(next).statusCode(200).body("email", equalTo(user.user().getEmail()));
        tokensOf(refresh(shop, next.getString("refresh_token")));
    }

    @Test
    @DisplayName("loses everything when an old refresh token comes back")
    void stolen() throws SQLException {
        RelyingParty shop = shop();
        String stolen = tokensOf(shop.exchange(shop.code("openid"))).getString("refresh_token");
        JsonPath next = tokensOf(refresh(shop, stolen));
        age(stolen);

        refresh(shop, stolen).statusCode(400).body("error", equalTo("invalid_grant"));

        refresh(shop, next.getString("refresh_token")).statusCode(400).body("error", equalTo("invalid_grant"));
        userInfo(next).statusCode(401);
        as(loginMasterHTTP()).when()
                .get("/v1/audit-log?event=user.application-token-reused&subject=" + user.user().getId())
                .then().statusCode(200)
                .body("content", hasSize(1))
                .body("content[0].actorType", equalTo("APPLICATION"))
                .body("content[0].actorId", equalTo(shop.id().toString()));
    }

    @Test
    @DisplayName("stops when the user logs out, unless the user let it go on without them")
    void loggedOut() {
        RelyingParty shop = shop();
        JsonPath bound = tokensOf(shop.exchange(shop.code("openid")));
        JsonPath offline = tokensOf(shop.exchange(shop.code("openid offline_access")));

        as(user).when().post("/v1/auth/logout-all").then().statusCode(200);

        refresh(shop, bound.getString("refresh_token")).statusCode(400).body("error", equalTo("invalid_grant"));
        userInfo(tokensOf(refresh(shop, offline.getString("refresh_token")))).statusCode(200);
    }

    @Test
    @DisplayName("gets no refresh token when it is not registered for them")
    void notRegistered() {
        RelyingParty shop = new RelyingParty(register(OAuthClientSamples.webApp().isTrusted(true)
                .grantTypes(Set.of(GrantType.AUTHORIZATION_CODE)))).logIn(user);

        shop.exchange(shop.code("openid")).statusCode(200).body("$", not(hasKey("refresh_token")));
    }

    @Test
    @DisplayName("needs the user again when they change the password, because somebody else may have known the old one")
    void anotherPassword() {
        RelyingParty shop = shop();
        JsonPath offline = tokensOf(shop.exchange(shop.code("openid offline_access")));

        as(user).body(new ChangePasswordDTO(PASSWORD, "another correct horse battery", null))
                .when().put("/v1/auth/password").then().statusCode(200);

        refresh(shop, offline.getString("refresh_token")).statusCode(400).body("error", equalTo("invalid_grant"));
        userInfo(offline).statusCode(401);
    }
}
