package org.janus.modules.authentication.adapter.in.web;

import com.nimbusds.jwt.SignedJWT;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authorization.application.dto.role.RoleDTO;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.text.ParseException;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
@Tag("integration")
@DisplayName("Refresh tokens")
class RefreshTokenTest extends BaseTest {

    @Inject
    DataSource dataSource;

    private static Response refresh(String refreshToken, UUID idempotencyKey) {
        return given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", idempotencyKey)
                .body(Map.of("refreshToken", refreshToken))
                .when().post("/v1/auth/refresh");
    }

    private static ValidatableResponse refresh(String refreshToken) {
        return refresh(refreshToken, UUID.randomUUID()).then();
    }

    private static TokenResponse tokensOf(ValidatableResponse response) {
        return response.statusCode(200).extract().jsonPath().getObject("data", TokenResponse.class);
    }

    private static ValidatableResponse whoAmI(String accessToken) {
        return given().header("Authorization", "Bearer " + accessToken).when().get("/v1/user/me").then();
    }

    /**
     * Makes it look as if the token was used a minute ago.
     */
    private void age(String refreshToken) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement update = connection.prepareStatement(
                     "UPDATE refresh_tokens SET used_at = used_at - INTERVAL '1 minute' WHERE token_hash = ?")) {
            update.setString(1, SecretTokens.hash(refreshToken));
            assertThat(update.executeUpdate()).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("are stored as a hash, so that whoever reads the database cannot use them")
    void hashed() {
        String token = createUserHTTP().refreshToken();

        assertThat(refreshTokenRepository.findByTokenHash(token)).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash(SecretTokens.hash(token))).isPresent();
    }

    @Test
    @DisplayName("last for a week")
    void lifetime() {
        assertThat(createUserHTTP().expRefreshToken())
                .isCloseTo(OffsetDateTime.now().plusDays(7), within(1, ChronoUnit.MINUTES));
    }

    @Test
    @DisplayName("are exchanged for new tokens of the same session")
    void exchanged() throws ParseException {
        TokenResponse login = createUserHTTP();

        TokenResponse refreshed = tokensOf(refresh(login.refreshToken()));

        assertThat(refreshed.token()).isNotEqualTo(login.token());
        assertThat(refreshed.refreshToken()).isNotEqualTo(login.refreshToken());
        assertThat(refreshed.user().getId()).isEqualTo(login.user().getId());
        assertThat(SignedJWT.parse(refreshed.token()).getJWTClaimsSet().getStringClaim("sid"))
                .isEqualTo(SignedJWT.parse(login.token()).getJWTClaimsSet().getStringClaim("sid"));
        whoAmI(refreshed.token()).statusCode(200);
        tokensOf(refresh(refreshed.refreshToken()));
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("work only once, even when two requests arrive together")
    void single() throws InterruptedException {
        String token = createUserHTTP().refreshToken();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Integer>> statuses = executor.invokeAll(
                    Collections.nCopies(8, () -> refresh(token, UUID.randomUUID()).statusCode()));

            assertThat(statuses).extracting(Future::resultNow)
                    .containsOnly(200, 401)
                    .containsOnlyOnce(200);
        }
    }

    @Test
    @DisplayName("do not end the session when a client sends one twice by accident")
    void accident() {
        TokenResponse login = createUserHTTP();
        TokenResponse refreshed = tokensOf(refresh(login.refreshToken()));

        refresh(login.refreshToken()).statusCode(401);

        whoAmI(refreshed.token()).statusCode(200);
        tokensOf(refresh(refreshed.refreshToken()));
    }

    @Test
    @DisplayName("end the session when one comes back later, because somebody else has it")
    void stolen() throws SQLException {
        TokenResponse login = createUserHTTP();
        TokenResponse refreshed = tokensOf(refresh(login.refreshToken()));
        age(login.refreshToken());

        refresh(login.refreshToken()).statusCode(401);

        refresh(refreshed.refreshToken()).statusCode(401);
        whoAmI(refreshed.token()).statusCode(401);
    }

    @Test
    @DisplayName("give the same answer to a request that is repeated because the answer was lost")
    void lostAnswer() {
        String token = createUserHTTP().refreshToken();
        UUID key = UUID.randomUUID();

        TokenResponse first = tokensOf(refresh(token, key).then());
        TokenResponse repeated = tokensOf(refresh(token, key).then());

        assertThat(repeated.refreshToken()).isEqualTo(first.refreshToken());
    }

    @Test
    @DisplayName("bring the roles that the user has now")
    void currentRoles() {
        TokenResponse master = loginMasterHTTP();
        TokenResponse login = createUserHTTP();
        RoleDTO role = createRoleHTTTP(master);
        createUserRoleHTTP(master, login, role);

        assertThat(tokensOf(refresh(login.refreshToken())).roles()).containsExactlyInAnyOrder("user", role.getSlug());
    }

    @Test
    @DisplayName("stop working when the user logs out")
    void loggedOut() {
        TokenResponse login = createUserHTTP();
        given().header("Authorization", "Bearer " + login.token())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType(ContentType.JSON)
                .when().post("/v1/auth/logout-all").then().statusCode(200);

        refresh(login.refreshToken()).statusCode(401)
                .body("code", equalTo("invalid_refresh_token"))
                .body("detail", equalTo("The refresh token is invalid or has expired"));
    }

    @Test
    @DisplayName("are refused when they were not issued here")
    void unknown() {
        refresh("something").statusCode(401);
    }

    @Test
    @DisplayName("are required")
    void missing() {
        refresh(" ").statusCode(400).body("errors[0].field", equalTo("refreshToken"));
    }
}
