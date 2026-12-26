package org.janus.modules.authentication.adapter.in.security;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.containsString;

@QuarkusTest
@Tag("integration")
@DisplayName("Access tokens")
class AccessTokenTest extends BaseTest {

    private static ValidatableResponse whoAmI(String token) {
        return given().header("Authorization", "Bearer " + token).when().get("/v1/user/me").then();
    }

    @Test
    @DisplayName("can be verified by anybody with the published keys")
    void publicVerification() throws Exception {
        TokenResponse login = createUserHTTP();
        SignedJWT token = SignedJWT.parse(login.token());
        JWKSet published = JWKSet.parse(given().get("/.well-known/jwks.json").asString());

        JWK key = published.getKeyByKeyId(token.getHeader().getKeyID());
        assertThat(key).isNotNull();
        assertThat(token.verify(new RSASSAVerifier(key.toRSAKey()))).isTrue();
        assertThat(token.getHeader().getType().getType()).isEqualTo("at+jwt");
    }

    @Test
    @DisplayName("tell who the user is, in which session and for a few minutes only")
    void claims() throws Exception {
        TokenResponse login = createUserHTTP();

        JWTClaimsSet claims = SignedJWT.parse(login.token()).getJWTClaimsSet();

        assertThat(claims.getIssuer()).isEqualTo("http://localhost:8081");
        assertThat(claims.getAudience()).containsExactly("janus");
        assertThat(claims.getSubject()).isEqualTo(login.user().getId().toString());
        assertThat(claims.getStringClaim("email")).isEqualTo(login.user().getEmail());
        assertThat(claims.getStringListClaim("groups")).containsExactly("user");
        assertThat(sessionRepository.findById(UUID.fromString(claims.getStringClaim("sid"))))
                .get().returns(login.user().getId(), SessionEntity::getUserId);
        assertThat(claims.getExpirationTime().toInstant())
                .isEqualTo(login.expToken().toInstant())
                .isCloseTo(Instant.now().plus(15, ChronoUnit.MINUTES), within(1, ChronoUnit.MINUTES));
    }

    @Test
    @DisplayName("stop working when their session ends")
    void endedSession() {
        String token = createUserHTTP().token();
        whoAmI(token).statusCode(200);

        given().header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType(ContentType.JSON)
                .when().post("/v1/auth/logout-all").then().statusCode(200);

        whoAmI(token).statusCode(401).header("WWW-Authenticate", containsString("error=\"invalid_token\""));
    }

    @Test
    @DisplayName("stop working when their user is deleted")
    void deletedUser() {
        String token = createUserHTTP().token();

        given().header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType(ContentType.JSON)
                .when().delete("/v1/user").then().statusCode(200);

        whoAmI(token).statusCode(401);
    }

    @Test
    @DisplayName("are refused when they were not issued here")
    void garbage() {
        whoAmI("not.a.token").statusCode(401).header("WWW-Authenticate", containsString("error=\"invalid_token\""));
    }
}
