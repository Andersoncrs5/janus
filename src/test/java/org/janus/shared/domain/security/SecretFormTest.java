package org.janus.shared.domain.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("SecretForm")
class SecretFormTest {

    private static final SecretForm FORM = new SecretForm("janus_");

    @Test
    @DisplayName("says what the secret is, and never repeats one")
    void generates() {
        List<String> secrets = Stream.generate(FORM::generate).limit(100).toList();

        assertThat(secrets).doesNotHaveDuplicates().allMatch(text -> text.matches("janus_[0-9A-Za-z]{42}"));
    }

    @Test
    @DisplayName("ends with a checksum, which tells a secret from another text that looks like one")
    void checksum() {
        // The CRC-32 of what comes before is 3667481915, calculated with another program
        String text = "janus_" + "0".repeat(36) + "40CNa7";

        assertThat(FORM.matches(text)).isTrue();
        assertThat(FORM.matches(text.replace("40CNa7", "40CNa8"))).isFalse();
    }

    @Test
    @DisplayName("knows its own secrets, and only as it wrote them")
    void matches() {
        String secret = FORM.generate();
        char first = secret.charAt(6);
        String changed = "janus_" + (first == 'a' ? 'b' : 'a') + secret.substring(7);

        assertThat(FORM.matches(secret)).isTrue();
        assertThat(FORM.matches(changed)).as("one letter is another one").isFalse();
        assertThat(new SecretForm("other_").matches(secret)).as("another kind of secret").isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "janus_", "janus_abc", "eyJhbGciOiJSUzI1NiJ9.e30.abc"})
    @DisplayName("is not the one of just any text")
    void otherTexts(String text) {
        assertThat(FORM.matches(text)).isFalse();
    }

    @Test
    @DisplayName("shows enough to recognize a secret, and not to use it")
    void start() {
        String secret = FORM.generate();

        assertThat(FORM.startOf(secret)).hasSize(10).isEqualTo(secret.substring(0, 10));
    }
}
