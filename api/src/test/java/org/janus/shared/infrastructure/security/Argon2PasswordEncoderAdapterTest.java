package org.janus.shared.infrastructure.security;

import org.janus.shared.domain.security.PasswordEncoderPort;
import org.janus.shared.infrastructure.properties.Argon2Properties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Argon2PasswordEncoderAdapter")
class Argon2PasswordEncoderAdapterTest {

    private static final PasswordEncoderPort ENCODER = encoder(2, 2048, 2);

    private static PasswordEncoderPort encoder(int iterations, int memoryKb, int parallelism) {
        return new Argon2PasswordEncoderAdapter(ConfigMappings.of(Argon2Properties.class, Map.of(
                "janus.security.argon2.iterations", String.valueOf(iterations),
                "janus.security.argon2.memory-kb", String.valueOf(memoryKb),
                "janus.security.argon2.parallelism", String.valueOf(parallelism))));
    }

    @Test
    @DisplayName("hashes with Argon2id, the configured costs and another salt every time")
    void encodes() {
        String hash = ENCODER.encode("the password");

        assertThat(hash).startsWith("$argon2id$v=19$m=2048,t=2,p=2$");
        assertThat(ENCODER.encode("the password")).isNotEqualTo(hash);
    }

    @ParameterizedTest
    @ValueSource(strings = {"the password", "a sênha com çãõ e 🔑", " "})
    @DisplayName("recognizes only the same password")
    void matches(String password) {
        String hash = ENCODER.encode(password);

        assertThat(ENCODER.matches(password, hash)).isTrue();
        assertThat(ENCODER.matches(password + " ", hash)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            "2, 2048, 2, false",
            "3, 4096, 3, false",
            "1, 2048, 2, true",
            "2, 1024, 2, true",
            "2, 2048, 1, true",
    })
    @DisplayName("recognizes the password of a hash with other costs, and tells when one of them is lower")
    void outdated(int iterations, int memoryKb, int parallelism, boolean outdated) {
        String hash = encoder(iterations, memoryKb, parallelism).encode("the password");

        assertThat(ENCODER.matches("the password", hash)).isTrue();
        assertThat(ENCODER.isOutdated(hash)).isEqualTo(outdated);
    }
}
