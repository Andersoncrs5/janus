package org.janus.shared.infrastructure.web.page;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Qute escapes what goes into HTML, as long as nobody tells it not to and it goes where the signs that it escapes end
 * something.
 */
@Tag("unit")
@DisplayName("The template")
class TemplatesTest {

    private static final Path FOLDER = Path.of("src/main/resources/templates");

    /**
     * They put together what other templates made, or what is part of Janus.
     */
    private static final List<String> FRAMES = List.of("page/layout.html", "page/api-reference.html");

    private static final Pattern UNESCAPED = Pattern.compile("\\.(raw|safe)\\b");
    private static final Pattern VALUE_WITHOUT_QUOTES = Pattern.compile("\\s[a-z-]+=\\s*\\{");
    private static final Pattern CODE = Pattern.compile("(?i)<script|<style|<iframe|<object|\\s(on[a-z]+|style)=");

    static Stream<String> templates() throws IOException {
        try (Stream<Path> files = Files.walk(FOLDER)) {
            return files.filter(file -> file.toString().endsWith(".html"))
                    .map(file -> FOLDER.relativize(file).toString())
                    .sorted().toList().stream();
        }
    }

    static Stream<String> contents() throws IOException {
        return templates().filter(template -> !FRAMES.contains(template) && !template.startsWith("email/"));
    }

    private static String read(String template) throws IOException {
        return Files.readString(FOLDER.resolve(template));
    }

    @ParameterizedTest
    @MethodSource("contents")
    @DisplayName("leaves no text as somebody typed it, and has no code of its own: ")
    void escapes(String template) throws IOException {
        assertThat(read(template)).doesNotContainPattern(UNESCAPED).doesNotContainPattern(CODE);
    }

    @ParameterizedTest
    @MethodSource("templates")
    @DisplayName("puts each value of an attribute between quotes, so that it cannot begin another: ")
    void quotes(String template) throws IOException {
        assertThat(read(template)).doesNotContainPattern(VALUE_WITHOUT_QUOTES);
    }
}
