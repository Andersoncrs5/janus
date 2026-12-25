package org.janus.shared.domain.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("TextMatch")
class TextMatchTest {

    @ParameterizedTest
    @CsvSource({
            "EXACT, a, true", "STARTS_WITH, a, true",
            "ENDS_WITH, an, false", "ENDS_WITH, ana, true",
            "CONTAINS, an, false", "CONTAINS, ana, true", "CONTAINS, ' an ', false"})
    @DisplayName("needs a text that is long enough to tell something")
    void minimum(TextMatch match, String text, boolean accepted) {
        assertThat(match.accepts(text)).isEqualTo(accepted);
    }

    @ParameterizedTest
    @EnumSource
    @DisplayName("has nothing against a filter that nobody uses")
    void withoutText(TextMatch match) {
        assertThat(match.accepts(null)).isTrue();
        assertThat(match.accepts("  ")).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"EXACT, ana", "STARTS_WITH, ana%", "ENDS_WITH, %ana", "CONTAINS, %ana%"})
    @DisplayName("says where the text has to be, for LIKE")
    void pattern(TextMatch match, String pattern) {
        assertThat(match.patternOf(" ana ")).isEqualTo(pattern);
    }

    @ParameterizedTest
    @CsvSource({"50%, %50\\%%", "a_b, %a\\_b%", "a\\b, %a\\\\b%"})
    @DisplayName("looks for the signs that mean something to LIKE as they are")
    void signs(String text, String pattern) {
        assertThat(TextMatch.CONTAINS.patternOf(text)).isEqualTo(pattern);
    }
}
