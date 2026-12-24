package org.janus.modules.apikey.domain.key;

import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ApiKeySecret")
class ApiKeySecretTest {

    @Test
    @DisplayName("says what it is, and never repeats")
    void generates() {
        List<String> secrets = Stream.generate(ApiKeySecret::generate).limit(100).map(ApiKeySecret::text).toList();

        assertThat(secrets).doesNotHaveDuplicates().allMatch(text -> text.matches("janus_[0-9A-Za-z]{42}"));
    }

    @Test
    @DisplayName("ends with a checksum, which tells a key from another text that looks like one")
    void checksum() {
        // The CRC-32 of what comes before is 3667481915, calculated with another program
        String text = "janus_" + "0".repeat(36) + "40CNa7";

        assertThat(ApiKeySecret.parse(text)).isPresent();
    }

    @Test
    @DisplayName("is read again only as it was written")
    void parses() {
        ApiKeySecret secret = ApiKeySecret.generate();
        char first = secret.text().charAt(6);
        String changed = "janus_" + (first == 'a' ? 'b' : 'a') + secret.text().substring(7);

        assertThat(ApiKeySecret.parse(secret.text())).contains(secret);
        assertThat(ApiKeySecret.parse(changed)).as("one letter is another one").isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "janus_", "janus_abc", "eyJhbGciOiJSUzI1NiJ9.e30.abc"})
    @DisplayName("is not just any text")
    void otherTexts(String text) {
        assertThat(ApiKeySecret.parse(text)).isEmpty();
    }

    @Test
    @DisplayName("is recognized by how it starts, and does not get into the log")
    void start() {
        ApiKeySecret secret = ApiKeySecret.generate();

        assertThat(secret.start()).hasSize(10).isEqualTo(secret.text().substring(0, 10));
        assertThat(secret).hasToString(secret.start() + "…");
        assertThat(secret.hash()).isEqualTo(SecretTokens.hash(secret.text()));
    }
}
