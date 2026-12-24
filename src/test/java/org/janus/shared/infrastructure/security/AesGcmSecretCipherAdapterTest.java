package org.janus.shared.infrastructure.security;

import org.janus.shared.infrastructure.properties.EncryptionProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AesGcmSecretCipherAdapter")
class AesGcmSecretCipherAdapterTest {

    private static final String KEY = keyOf('a');
    private static final String OLD_KEY = keyOf('b');

    private final AesGcmSecretCipherAdapter cipher = cipher(Map.of("key", KEY));

    private static String keyOf(char letter) {
        return Base64.getEncoder().encodeToString(String.valueOf(letter).repeat(32).getBytes(StandardCharsets.UTF_8));
    }

    private static AesGcmSecretCipherAdapter cipher(Map<String, String> properties) {
        Map<String, String> configuration = new HashMap<>();
        properties.forEach((name, value) -> configuration.put("janus.security.encryption." + name, value));
        return new AesGcmSecretCipherAdapter(ConfigMappings.of(EncryptionProperties.class, configuration));
    }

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
        String old = cipher(Map.of("key", OLD_KEY)).encrypt("a secret", "mfa");
        AesGcmSecretCipherAdapter rotated = cipher(Map.of("key", KEY, "previous-keys[0]", OLD_KEY));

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

    @ParameterizedTest
    @ValueSource(strings = {"c2hvcnQ=", "not base64!"})
    @DisplayName("does not start with a key that is not 32 bytes in base64")
    void rejectsWeakKey(String key) {
        Map<String, String> properties = Map.of("key", key);

        assertThatThrownBy(() -> cipher(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("janus.security.encryption.key must be 32 bytes in base64")
                .hasMessageNotContaining(key);
    }
}
