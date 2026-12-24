package org.janus.modules.authentication.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.specification.RequestSpecification;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;

@QuarkusTest
@DisplayName("/v1/refresh-token")
class RefreshTokenControllerTest extends BaseTest {

    private static final String URL = "/v1/refresh-token";

    private static RequestSpecification as(TokenResponse user) {
        return given().header("Idempotency-Key", UUID.randomUUID()).auth().oauth2(user.token());
    }

    private RefreshTokenEntity newRefreshToken(UUID userId) {
        return initRefreshToken(initSession(userId).getId(), userId, "hash-" + UUID.randomUUID());
    }

    @Test
    @DisplayName("DELETE /me revokes every refresh token of the caller and only theirs")
    void revokesOwnTokens() {
        TokenResponse master = loginMasterHTTP();
        RefreshTokenEntity own = newRefreshToken(master.user().getId());
        RefreshTokenEntity fromSomeoneElse = newRefreshToken(initUser().getId());

        as(master).delete(URL + "/me").then()
                .statusCode(200)
                .body("data", greaterThanOrEqualTo(1));

        assertThat(refreshTokenRepository.findById(own.getId())).get()
                .returns(true, RefreshTokenEntity::getIsRevoked);
        assertThat(refreshTokenRepository.findById(fromSomeoneElse.getId())).get()
                .returns(false, RefreshTokenEntity::getIsRevoked);
    }

    @Test
    @DisplayName("DELETE /{id} removes one token")
    void deletesById() {
        RefreshTokenEntity token = newRefreshToken(initUser().getId());

        as(loginMasterHTTP()).delete(URL + "/" + token.getId()).then().statusCode(204).body(emptyString());

        assertThat(refreshTokenRepository.findById(token.getId())).isEmpty();
    }

    @Test
    @DisplayName("DELETE /{id} is 404 when there is no such token")
    void unknownId() {
        as(loginMasterHTTP()).delete(URL + "/" + UUID.randomUUID()).then()
                .statusCode(404)
                .body("code", equalTo("not_found"));
    }

    @Test
    @DisplayName("needs a signed in user")
    void needsAuthentication() {
        given().header("Idempotency-Key", UUID.randomUUID()).delete(URL + "/me").then().statusCode(401);
    }
}
