package org.janus.shared.infrastructure.security;

import org.janus.support.TestKeys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("AesGcmSecretCipherAdapter")
class AesGcmSecretCipherAdapterTest {

    private final AesGcmSecretCipherAdapter cipher = new AesGcmSecretCipherAdapter(TestKeys.of('a'));

    @ParameterizedTest
    @ValueSource(strings = {"", "a secret", "segredo com acentuação e 🔑"})
    @DisplayName("gives the secret back")
    void roundTrip(String secret) {
        String encrypted = cipher.encrypt(secret, "mfa");

        assertThat(cipher.decrypt(encrypted, "mfa")).isEqualTo(secret);
        if (!secret.isEmpty()) {
            assertThat(encrypted).doesNotContain(secret);
        }
    }

    @Test
    @DisplayName("never encrypts to the same text twice")
    void isRandomized() {
        assertThat(Stream.generate(() -> cipher.encrypt("a secret", "mfa")).limit(20)).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("does not decrypt what was encrypted for another purpose")
    void isBoundToThePurpose() {
        String encrypted = cipher.encrypt("a secret", "mfa");

        assertThatThrownBy(() -> cipher.decrypt(encrypted, "signing-key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The secret was changed or was encrypted for another purpose");
    }

    @Test
    @DisplayName("notices any change in the text")
    void detectsChanges() {
        String encrypted = cipher.encrypt("a secret", "mfa");
        char last = encrypted.charAt(encrypted.length() - 3);
        String changed = encrypted.substring(0, encrypted.length() - 3) + (last == 'A' ? 'B' : 'A')
                + encrypted.substring(encrypted.length() - 2);

        assertThatThrownBy(() -> cipher.decrypt(changed, "mfa")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("still decrypts with a previous key, and encrypts with the current one")
    void acceptsPreviousKeys() {
        String old = new AesGcmSecretCipherAdapter(TestKeys.of('b')).encrypt("a secret", "mfa");
        AesGcmSecretCipherAdapter rotated = new AesGcmSecretCipherAdapter(TestKeys.of('a', 'b'));

        assertThat(rotated.decrypt(old, "mfa")).isEqualTo("a secret");
        assertThat(cipher.decrypt(rotated.encrypt("a secret", "mfa"), "mfa")).isEqualTo("a secret");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "garbage", "v1.unknown.AAAA", "v9.a.b"})
    @DisplayName("says that the key is not known, instead of guessing")
    void unknownKey(String encrypted) {
        assertThatThrownBy(() -> cipher.decrypt(encrypted, "mfa"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The secret was encrypted with a key that is not in janus.security.encryption");
    }
}
