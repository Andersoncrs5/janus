package org.janus.modules.oauth.domain.login;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("What the application wants the user to do")
class PromptTest {

    @ParameterizedTest
    @CsvSource({"'none', true", "'login consent select_account create', true", "'', true",
            "'login other', false", "'LOGIN', false", "'none login', false"})
    @DisplayName("has the words of OpenID Connect, and nothing goes together with none")
    void valid(String text, boolean valid) {
        Set<String> words = text.isEmpty() ? Set.of() : Set.of(text.split(" "));

        assertThat(Prompt.areValid(words)).isEqualTo(valid);
    }
}
