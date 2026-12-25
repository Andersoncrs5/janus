package org.janus.modules.social.adapter.out.provider;

import org.janus.support.TestClock;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.security.KeyPair;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("AppleClientSecret")
class AppleClientSecretTest {

    private static final KeyPair KEYS = AppleKeys.generate();

    private final TestClock clock = new TestClock();

    private String secret(String privateKey) {
        return new AppleClientSecret("com.example.janus", "TEAM123456", "KEY1234567", privateKey, clock).get();
    }

    static Stream<Arguments> forms() {
        String file = AppleKeys.file(KEYS);
        return Stream.of(
                argumentSet("the file as it is", file),
                argumentSet("one line, as the variables of some systems have it", file.replace("\n", "\\n")),
                argumentSet("only what is between the first line and the last one",
                        file.replaceAll("-----.*-----|\n", "")));
    }

    @ParameterizedTest
    @MethodSource("forms")
    @DisplayName("is signed with the key of the application, which may be written as ")
    void signs(String privateKey) throws Exception {
        JsonWebSignature signed = new JsonWebSignature();
        signed.setCompactSerialization(secret(privateKey));
        signed.setKey(KEYS.getPublic());

        assertThat(signed.verifySignature()).isTrue();
        assertThat(signed.getHeader("alg")).isEqualTo("ES256");
        assertThat(signed.getKeyIdHeaderValue()).isEqualTo("KEY1234567");
        assertThat(JwtClaims.parse(signed.getPayload()).getClaimsMap()).isEqualTo(Map.of(
                "iss", "TEAM123456",
                "sub", "com.example.janus",
                "aud", "https://appleid.apple.com",
                "iat", clock.instant().getEpochSecond(),
                "exp", clock.instant().getEpochSecond() + 300));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not a key", "AAAA"})
    @DisplayName("needs the key that Apple gave: ")
    void wrongKey(String privateKey) {
        assertThatIllegalArgumentException().isThrownBy(() -> secret(privateKey))
                .withMessageContaining(".p8").withMessageNotContaining("AAAA");
    }
}
