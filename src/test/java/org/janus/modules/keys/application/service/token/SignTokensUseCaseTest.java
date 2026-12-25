package org.janus.modules.keys.application.service.token;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.janus.modules.keys.application.service.key.KeyRing;
import org.janus.modules.keys.application.service.key.KeySamples;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.NumericDate;
import org.jose4j.jwx.JsonWebStructure;
import org.jose4j.keys.HmacKey;
import org.jose4j.lang.JoseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SignTokensUseCase")
class SignTokensUseCaseTest {

    private static final SigningKeyEntity KEY = KeySamples.quickCodec()
            .generate(OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC));
    private static final SigningKeyEntity FOREIGN_KEY = KeySamples.quickCodec()
            .generate(OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC));
    private static final Map<String, Object> CLAIMS =
            Map.of("sub", "someone", "aud", "janus", "groups", List.of("user", "admin"));
    private static final Duration LIFETIME = Duration.ofMinutes(15);

    @Mock
    SigningKeyRepository repository;

    TestClock clock = new TestClock();
    SignTokensUseCase signer;

    @BeforeEach
    void setUp() {
        lenient().when(repository.findPublished()).thenReturn(List.of(KEY));
        signer = signer("https://id.janus.org", repository);
    }

    private SignTokensUseCase signer(String issuer, SigningKeyRepository keys) {
        return new SignTokensUseCase(
                new KeyRing(keys, KeySamples.quickCodec(), KeySamples.properties(), clock),
                ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", issuer)),
                clock);
    }

    private String token() {
        return signer.sign(TokenType.ACCESS, CLAIMS, LIFETIME).value();
    }

    private static String changed(String token) {
        String[] parts = token.split("\\.");
        String claims = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                .replace("someone", "another");
        parts[1] = Base64.getUrlEncoder().withoutPadding().encodeToString(claims.getBytes(StandardCharsets.UTF_8));
        return String.join(".", parts);
    }

    @Nested
    @DisplayName("signs")
    class Signs {

        @Test
        @DisplayName("says in the header which key signed and what the token is")
        void header() throws JoseException {
            JsonWebSignature jws = (JsonWebSignature) JsonWebStructure.fromCompactSerialization(token());

            assertThat(jws.getHeaders().getFullHeaderAsJsonString())
                    .isEqualTo("{\"alg\":\"RS256\",\"kid\":\"" + KEY.getKid() + "\",\"typ\":\"at+jwt\"}");
        }

        @Test
        @DisplayName("adds who issued the token, when, for how long and an identifier of its own")
        void standardClaims() {
            long now = TestClock.START.getEpochSecond();

            SignedToken token = signer.sign(TokenType.ACCESS, CLAIMS, LIFETIME);
            Map<String, Object> claims = signer.verify(TokenType.ACCESS, "janus", token.value()).orElseThrow();

            assertThat(claims)
                    .containsAllEntriesOf(CLAIMS)
                    .containsEntry("iss", "https://id.janus.org")
                    .containsEntry("iat", now)
                    .containsEntry("nbf", now)
                    .containsEntry("exp", now + 900)
                    .containsEntry("jti", token.id());
            assertThat(token.expiresAt()).isEqualTo(clock.now().plusMinutes(15));
            assertThat(signer.sign(TokenType.ACCESS, CLAIMS, LIFETIME).id()).isNotEqualTo(token.id());
        }
    }

    @Nested
    @DisplayName("verifies")
    class Verifies {

        @Test
        @DisplayName("accepts a token until it expires, with half a minute for clocks that differ")
        void expires() {
            String token = token();

            clock.advance(LIFETIME.plusSeconds(29));
            assertThat(signer.verify(TokenType.ACCESS, "janus", token)).isPresent();
            clock.advance(Duration.ofSeconds(2));
            assertThat(signer.verify(TokenType.ACCESS, "janus", token)).isEmpty();
        }

        @Test
        @DisplayName("refuses a token of another kind or for somebody else")
        void otherPurpose() {
            String idToken = signer.sign(TokenType.ID, CLAIMS, LIFETIME).value();

            assertThat(signer.verify(TokenType.ACCESS, "janus", idToken)).isEmpty();
            assertThat(signer.verify(TokenType.ID, "janus", idToken)).isPresent();
            assertThat(signer.verify(TokenType.ACCESS, "another-api", token())).isEmpty();
        }

        @Test
        @DisplayName("refuses a token of another issuer, even if it used the same key")
        void otherIssuer() {
            String token = signer("https://other.org", repository).sign(TokenType.ACCESS, CLAIMS, LIFETIME).value();

            assertThat(signer.verify(TokenType.ACCESS, "janus", token)).isEmpty();
        }

        @Test
        @DisplayName("refuses a token signed with a key that is not ours")
        void foreignKey(@Mock SigningKeyRepository foreignKeys) {
            when(foreignKeys.findPublished()).thenReturn(List.of(FOREIGN_KEY));
            String token = signer("https://id.janus.org", foreignKeys).sign(TokenType.ACCESS, CLAIMS, LIFETIME).value();

            assertThat(signer.verify(TokenType.ACCESS, "janus", token)).isEmpty();
        }

        @Test
        @DisplayName("refuses claims that were changed after the signature")
        void changedClaims() {
            assertThat(signer.verify(TokenType.ACCESS, "janus", changed(token()))).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = {"none", "HS256"})
        @DisplayName("accepts only the algorithm of its keys, whatever the header of the token says")
        void otherAlgorithm(String algorithm) throws JoseException {
            JsonWebSignature jws = new JsonWebSignature();
            jws.setAlgorithmConstraints(AlgorithmConstraints.NO_CONSTRAINTS);
            jws.setAlgorithmHeaderValue(algorithm);
            jws.setKeyIdHeaderValue(KEY.getKid());
            jws.setHeader("typ", "at+jwt");
            if (algorithm.equals("HS256")) {
                jws.setKey(new HmacKey(KEY.getPublicKey().getBytes(StandardCharsets.UTF_8)));
            }
            jws.setPayload("{\"iss\":\"https://id.janus.org\",\"sub\":\"someone\",\"aud\":\"janus\",\"exp\":"
                    + (TestClock.START.getEpochSecond() + 900) + "}");

            assertThat(signer.verify(TokenType.ACCESS, "janus", jws.getCompactSerialization())).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = {"exp", "sub", "iss", "aud", "something else"})
        @DisplayName("needs every claim that it checks, even with a good signature")
        void missingClaim(String missing) throws JoseException {
            JwtClaims claims = new JwtClaims();
            claims.setIssuer("https://id.janus.org");
            claims.setSubject("someone");
            claims.setAudience("janus");
            claims.setExpirationTime(NumericDate.fromSeconds(TestClock.START.getEpochSecond() + 900));
            claims.unsetClaim(missing);
            JsonWebSignature jws = new JsonWebSignature();
            jws.setAlgorithmHeaderValue("RS256");
            jws.setKeyIdHeaderValue(KEY.getKid());
            jws.setHeader("typ", "at+jwt");
            jws.setKey(KeySamples.quickCodec().read(KEY).privateKey());
            jws.setPayload(claims.toJson());

            assertThat(signer.verify(TokenType.ACCESS, "janus", jws.getCompactSerialization()).isPresent())
                    .isEqualTo(missing.equals("something else"));
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "garbage", "a.b.c", "e30.e30.", "..", "a.b.c.d.e"})
        @DisplayName("refuses what is not even a token")
        void notAToken(String text) {
            assertThat(signer.verify(TokenType.ACCESS, "janus", text)).isEmpty();
        }

        @Test
        @DisplayName("does not call a token invalid because the keys could not be read")
        void databaseDown() {
            String token = token();
            when(repository.findPublished()).thenThrow(new IllegalStateException("connection refused"));
            clock.advance(Duration.ofMinutes(1));

            assertThatThrownBy(() -> signer.verify(TokenType.ACCESS, "janus", token))
                    .hasMessage("connection refused");
        }
    }

    @Nested
    @DisplayName("looks after the tokens")
    class Reads {

        @Test
        @DisplayName("reads a token for anybody to who looks after the tokens, as long as it is good")
        void reads() {
            String token = signer.sign(TokenType.ACCESS, Map.of("sub", "someone", "aud", "another-api"), LIFETIME).value();
            String foreign = signer("https://other.org", repository).sign(TokenType.ACCESS, CLAIMS, LIFETIME).value();

            assertThat(signer.read(TokenType.ACCESS, token)).get(InstanceOfAssertFactories.MAP)
                    .containsEntry("sub", "someone").containsEntry("aud", "another-api");
            assertThat(signer.read(TokenType.ID, token)).isEmpty();
            assertThat(signer.read(TokenType.ACCESS, foreign)).isEmpty();
            clock.advance(LIFETIME.plusSeconds(31));
            assertThat(signer.read(TokenType.ACCESS, token)).isEmpty();
        }

        @Test
        @DisplayName("recognizes a token of any age that it signed, also after another key took the place of its key")
        void recognizes() {
            String token = signer.sign(TokenType.ID, Map.of("sub", "someone", "aud", "shop"), LIFETIME).value();
            clock.advance(Duration.ofDays(400));
            when(repository.findPublished()).thenReturn(List.of());
            when(repository.findByKid(KEY.getKid())).thenReturn(Optional.of(KEY));

            assertThat(signer.read(TokenType.ID, token)).isEmpty();
            assertThat(signer.recognize(TokenType.ID, token)).get(InstanceOfAssertFactories.MAP)
                    .containsEntry("sub", "someone").containsEntry("aud", "shop");
        }

        @Test
        @DisplayName("does not recognize a token of another kind, of another issuer, or that somebody changed")
        void doesNotRecognize() {
            String token = token();
            String foreign = signer("https://other.org", repository).sign(TokenType.ACCESS, CLAIMS, LIFETIME).value();

            assertThat(signer.recognize(TokenType.ACCESS, token)).isPresent();
            assertThat(signer.recognize(TokenType.ID, token)).isEmpty();
            assertThat(signer.recognize(TokenType.ACCESS, foreign)).isEmpty();
            assertThat(signer.recognize(TokenType.ACCESS, changed(token))).isEmpty();
            assertThat(signer.recognize(TokenType.ACCESS, "garbage")).isEmpty();
        }
    }
}
