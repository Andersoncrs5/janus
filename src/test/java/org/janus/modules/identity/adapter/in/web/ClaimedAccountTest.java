package org.janus.modules.identity.adapter.in.web;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.janus.modules.apikey.ApiKeySamples;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.auth.IFindAuthenticationMethodsUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Whoever opens an account with the e-mail of somebody else may leave there more ways to get in than the password.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("Resetting the password of an account whose e-mail nobody confirmed")
class ClaimedAccountTest extends BaseTest {

    private static final String ANOTHER = "another horse battery staple";

    @Inject
    IManageSocialLoginsUseCase socialLogins;

    @Inject
    IFindAuthenticationMethodsUseCase methods;

    @Inject
    ApiKeyRepository apiKeys;

    private final SocialProfile profile = new SocialProfile("google", UUID.randomUUID().toString(), null, false, "Eva");

    private void resetPassword(String email) {
        given().contentType(ContentType.JSON).header("X-Forwarded-For", anyAddress())
                .header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("email", email))
                .when().post("/v1/auth/password-reset").then().statusCode(202);
        given().contentType(ContentType.JSON).header("Idempotency-Key", UUID.randomUUID())
                .body(Map.of("token", tokenIn(lastMailTo(email, "Reset your password")),
                        "password", ANOTHER))
                .when().post("/v1/auth/password-reset/complete").then().statusCode(200);
    }

    private static int statusWithKey(String key) {
        return given().header("X-API-Key", key).when().get("/v1/access/me").statusCode();
    }

    @Test
    @DisplayName("takes away every other way to get in, because it may be of somebody else")
    void claims() {
        TokenResponse user = createUserHTTP();
        UUID id = user.user().getId();
        ApiKeySecret secret = ApiKeySecret.generate();
        apiKeys.insert(ApiKeySamples.keyOf(id, secret, "users:read"));
        assertThat(statusWithKey(secret.text())).isEqualTo(200);
        addPasskeyHTTP(user);
        addAuthenticatorHTTP(user);
        socialLogins.add(id, profile);
        assertThat(methods.execute(id)).hasSize(4);

        resetPassword(user.user().getEmail());

        assertThat(methods.execute(id)).containsExactly(AuthenticationMethod.PASSWORD);
        assertThat(statusWithKey(secret.text())).isEqualTo(401);
        as(user).get("/v1/user/me").then().statusCode(401);
    }

    @Test
    @DisplayName("ends the sessions too when the account had no password")
    void withoutPassword() {
        UserEntity user = userRepository.insert(UserEntity.builder()
                .email("ana.%s@example.org".formatted(UUID.randomUUID())).fullName("Ana").isActive(true).build());
        socialLogins.add(user.getId(), profile);
        SessionEntity session = initSession(user.getId());

        resetPassword(user.getEmail());

        assertThat(sessionRepository.findById(session.getId()).orElseThrow().getIsRevoked()).isTrue();
        assertThat(socialLogins.find(user.getId())).isEmpty();
    }
}
