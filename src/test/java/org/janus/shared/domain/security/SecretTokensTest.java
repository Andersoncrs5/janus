package org.janus.shared.domain.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("SecretTokens")
class SecretTokensTest {

    @Test
    @DisplayName("are long, random and safe in URLs")
    void generates() {
        assertThat(Stream.generate(SecretTokens::generate).limit(100))
                .doesNotHaveDuplicates()
                .allSatisfy(token -> assertThat(token).matches("[A-Za-z0-9_-]{43}"));
    }

    @Test
    @DisplayName("are stored as their SHA-256")
    void hashes() {
        assertThat(SecretTokens.hash("abc")).isEqualTo("ungWv48Bz-pBQUDeXa4iI7ADYaOWF3qctBD_YfIAFa0");
        assertThat(SecretTokens.hash("abd")).isNotEqualTo(SecretTokens.hash("abc"));
    }
}
