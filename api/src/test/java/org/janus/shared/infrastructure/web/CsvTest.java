package org.janus.shared.infrastructure.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Csv")
class CsvTest {

    @Test
    @DisplayName("separates the values with commas, and leaves the ones that do not exist empty")
    void line() {
        assertThat(Csv.line("a", null, 3, "last")).isEqualTo("a,,3,last\r\n");
    }

    @ParameterizedTest
    @CsvSource(quoteCharacter = '`', value = {
            "`a,b`, `\"a,b\"`",
            "`say \"hi\"`, `\"say \"\"hi\"\"\"`",
            "`two\nlines`, `\"two\nlines\"`",
            "plain, plain",
    })
    @DisplayName("puts quotes around what would break the line")
    void quotes(String value, String expected) {
        assertThat(Csv.line(value)).isEqualTo(expected + "\r\n");
    }

    @ParameterizedTest
    @ValueSource(strings = {"=HYPERLINK(1)", "+1", "-1", "@SUM(1)", "\tx"})
    @DisplayName("does not let a text run as a formula in a spreadsheet")
    void formulas(String value) {
        assertThat(Csv.line(value)).isEqualTo("'" + value + "\r\n");
    }
}
