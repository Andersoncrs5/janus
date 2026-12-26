package org.janus.shared.infrastructure.security;

import org.janus.support.TestKeys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("EncryptionKeys")
class EncryptionKeysTest {

    @Test
    @DisplayName("finds each key by an id that stays the same when the key becomes a previous one")
    void find() {
        EncryptionKeys.Key old = TestKeys.of('b').current();
        EncryptionKeys keys = TestKeys.of('a', 'b');

        assertThat(keys.find(old.id())).hasValueSatisfying(key -> assertThat(key.bytes()).isEqualTo(old.bytes()));
        assertThat(keys.find(keys.current().id())).contains(keys.current());
        assertThat(keys.current().id()).isEqualTo(TestKeys.of('a').current().id()).isNotEqualTo(old.id());
        assertThat(keys.find("unknown")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"c2hvcnQ=", "not base64!"})
    @DisplayName("do not let the application start with a key that is not 32 bytes in base64")
    void rejectsWeakKey(String key) {
        assertThatThrownBy(() -> TestKeys.withKey(key))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("janus.security.encryption.key must be 32 bytes in base64")
                .hasMessageNotContaining(key);
    }
}
