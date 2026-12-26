package org.janus.modules.oauth.domain.login;

import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("The challenge that comes with a login")
class CodeChallengeTest {

    /**
     * The example of RFC 7636, appendix B.
     */
    private static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
    private static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    @Test
    @DisplayName("is answered by the application that made it")
    void answered() {
        assertThat(CodeChallenge.parse(CHALLENGE)).hasValueSatisfying(challenge ->
                assertThat(challenge.isAnsweredBy(VERIFIER)).isTrue());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXl",
            CHALLENGE,
            "too-short"
    })
    @DisplayName("is not answered by anything else")
    void notAnswered(String verifier) {
        assertThat(new CodeChallenge(CHALLENGE).isAnsweredBy(verifier)).isFalse();
    }

    static Stream<String> allowedVerifiers() {
        return Stream.of("a".repeat(43), "a".repeat(128), "A0-._~".repeat(8));
    }

    @ParameterizedTest
    @MethodSource("allowedVerifiers")
    @DisplayName("is answered by every verifier that the standard allows")
    void allowed(String verifier) {
        assertThat(new CodeChallenge(SecretTokens.hash(verifier)).isAnsweredBy(verifier)).isTrue();
    }

    static Stream<String> forbiddenVerifiers() {
        return Stream.of("a".repeat(42), "a".repeat(129), "a".repeat(42) + "+", "a".repeat(42) + "é");
    }

    @ParameterizedTest
    @MethodSource("forbiddenVerifiers")
    @DisplayName("is not answered by a verifier that is easy to guess or that the standard forbids")
    void forbidden(String verifier) {
        assertThat(new CodeChallenge(SecretTokens.hash(verifier)).isAnsweredBy(verifier)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", CHALLENGE + "a", CHALLENGE + "=", "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw+cM"})
    @DisplayName("has to be a SHA-256 in base64url")
    void invalid(String text) {
        assertThat(CodeChallenge.parse(text)).isEmpty();
    }
}
