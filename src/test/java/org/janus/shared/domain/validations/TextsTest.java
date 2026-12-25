package org.janus.shared.domain.validations;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("What another system said")
class TextsTest {

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r", "\u0085", "\u2028", "\u001B[2K", "\0", "\u202E"})
    @DisplayName("does not begin a line of its own in the log, and does not hide the one before: ")
    void oneLine(String sign) {
        String said = Texts.forLog("Try later" + sign + "2026-01-01 INFO Ana logged in");

        assertThat(Texts.isSingleLine(said)).isTrue();
        assertThat(said).startsWith("Try later ").endsWith("2026-01-01 INFO Ana logged in");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "550 5.1.1 <ana.souza+work@example.com>: Recipient address rejected | 550 5.1.1 <…@example.com>: Recipient address rejected",
            "ana@example.com and rui@example.org are gone | …@example.com and …@example.org are gone",
            "The answer was 503 | The answer was 503"})
    @DisplayName("tells which mail server it is about, and not who the person is")
    void addresses(String said, String logged) {
        assertThat(Texts.forLog(said)).isEqualTo(logged);
    }

    @Test
    @DisplayName("ends somewhere")
    void ends() {
        assertThat(Texts.forLog("a".repeat(501))).isEqualTo("a".repeat(500) + "…");
        assertThat(Texts.forLog("a".repeat(500))).isEqualTo("a".repeat(500));
    }

    @Test
    @DisplayName("may be nothing")
    void nothing() {
        assertThat(Texts.forLog(null)).isEqualTo("nothing");
    }
}
