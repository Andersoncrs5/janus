package org.janus.modules.oauth.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.login.AuthorizationCode;
import org.janus.modules.oauth.domain.login.CodeChallenge;
import org.janus.modules.oauth.domain.login.UsedCode;
import org.janus.modules.oauth.port.out.AuthorizationCodeRepository;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("AuthorizationCodeRepositoryJdbc")
class AuthorizationCodeRepositoryJdbcTest extends BaseTest {

    @Inject
    AuthorizationCodeRepository repository;

    private AuthorizationCode.AuthorizationCodeBuilder code() {
        return AuthorizationCode.builder()
                .id(UUID.randomUUID())
                .clientId(oauthClients.insert(OAuthClientSamples.webApp().build()).getId())
                .sessionId(initSession(initUser().getId()).getId())
                .redirectUri("https://shop.example.org/callback?from=janus")
                .scopes(Set.of("openid", "orders:read"))
                .expiresAt(OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(1).truncatedTo(ChronoUnit.MICROS));
    }

    static Stream<Arguments> codes() {
        return Stream.of(
                argumentSet("with everything", "https://api.example.org", "n-0S6_WzA2Mj",
                        new CodeChallenge("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")),
                argumentSet("with no more than it needs", null, null, null));
    }

    @ParameterizedTest
    @MethodSource("codes")
    @DisplayName("tells what a code is for, and whether somebody used it before")
    void uses(String resource, String nonce, CodeChallenge challenge) {
        AuthorizationCode code = code().resource(resource).nonce(nonce).challenge(challenge).build();
        repository.insert("hash", code);

        assertThat(repository.use("hash")).contains(new UsedCode(code, 1));
        assertThat(repository.use("hash")).contains(new UsedCode(code, 2));
        assertThat(repository.use("unknown")).isEmpty();
    }

    @Test
    @DisplayName("forgets the codes of a session that is deleted")
    void deletedSession() {
        AuthorizationCode code = code().build();
        repository.insert("hash", code);

        sessionRepository.deleteForceById(code.sessionId());

        assertThat(repository.use("hash")).isEmpty();
    }
}
