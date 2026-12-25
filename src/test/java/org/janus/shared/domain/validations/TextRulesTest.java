package org.janus.shared.domain.validations;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Rules for texts")
class TextRulesTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();

    record Texts(@SingleLine String name, @PlainText String description, @JsonObjectText String json) {
    }

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    private static Set<String> problems(Texts texts) {
        return FACTORY.getValidator().validate(texts).stream()
                .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                .collect(Collectors.toSet());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "Ana Souza", "José d'Ávila-Conceição", "山田 太郎", "محمد", "می‌خواهم", "Dev 👩‍💻", "<b>Ana</b>"})
    @DisplayName("let the names of all people through, also with signs that a page has to escape: ")
    void names(String text) {
        assertThat(problems(new Texts(text, text, null))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"\0", "\u0007", "\u001B[31m", "\u007F", "\u0085", "\u2028", "\u202E", "\u2066", "\uFEFF", "\uD800"})
    @DisplayName("refuse what nobody sees, but which breaks the database, a log or how a name looks")
    void invisible(String text) {
        assertThat(problems(new Texts("Ana" + text + "Souza", "Ana" + text, null))).containsExactlyInAnyOrder(
                "name must not have line breaks or invisible characters",
                "description must not have invisible characters");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\t"})
    @DisplayName("let only descriptions have more than one line")
    void lines(String text) {
        assertThat(problems(new Texts("Ana" + text + "Bcc: eve@example.org", "One" + text + "two", null)))
                .containsExactly("name must not have line breaks or invisible characters");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"{}", " {\"a\": {\"b\": [1, null, \"c\"]}} "})
    @DisplayName("let JSON objects through: ")
    void json(String text) {
        assertThat(problems(new Texts(null, null, text))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "text", "[]", "1", "null", "{", "{\"a\":1", "{} {}", "{'a':1}", "{\"a\":1,\"a\":2}",
            "{\"a\":\"\\u0000\"}"})
    @DisplayName("refuse what is no JSON object, or what the database cannot keep: ")
    void noJson(String text) {
        assertThat(problems(new Texts(null, null, text))).containsExactly("json must be a JSON object");
    }

    @Test
    @DisplayName("refuse JSON that is nested on and on")
    void deep() {
        assertThat(problems(new Texts(null, null, "{\"a\":".repeat(2000) + "1" + "}".repeat(2000)))).isNotEmpty();
    }
}
