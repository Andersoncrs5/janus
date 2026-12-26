package org.janus.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@Tag("architecture")
@DisplayName("A guide")
class GuideLinksTest {

    private static final Pattern CODE = Pattern.compile("(?ms)^ *```.*?^ *```");
    private static final Pattern LINK = Pattern.compile("(?m)(?:]\\(|^\\[[^]]+]: )(?!https?:|mailto:)([^)\\s]+)");
    private static final Path REPOSITORY = Path.of("..");
    private static final int DEEPEST = 4;
    private static final Pattern NAME_OF_A_TEST = Pattern.compile("`([A-Z]\\w+Test)`");
    private static final Pattern HEADING = Pattern.compile("(?m)^#+ +(.+)$");

    static Stream<Path> guides() throws IOException {
        try (Stream<Path> all = Files.walk(REPOSITORY, DEEPEST)) {
            return all.filter(file -> file.toString().endsWith(".md") && !isOfSomebodyElse(file)).sorted().toList().stream();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guides")
    @DisplayName("only has links to files and headings that exist: ")
    void links(Path guide) {
        List<String> broken = LINK.matcher(textOf(guide)).results()
                .map(link -> link.group(1))
                .filter(link -> !exists(guide, link))
                .toList();

        assertThat(broken).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guides")
    @DisplayName("only names tests that exist: ")
    void tests(Path guide) throws IOException {
        try (Stream<Path> sources = Files.walk(Path.of("src/test/java"))) {
            Set<String> known = sources.map(file -> file.getFileName().toString().replace(".java", ""))
                    .collect(Collectors.toSet());

            assertThat(NAME_OF_A_TEST.matcher(textOf(guide)).results().map(name -> name.group(1))).isSubsetOf(known);
        }
    }

    private static boolean isOfSomebodyElse(Path file) {
        return file.toString().contains("/node_modules/") || file.toString().contains("/target/");
    }

    private static boolean exists(Path guide, String link) {
        String[] parts = link.split("#", 2);
        Path target = parts[0].isEmpty() ? guide : guide.resolveSibling(parts[0]).normalize();
        return Files.exists(target) && (parts.length == 1 || anchorsOf(target).contains(parts[1]));
    }

    /**
     * The names that GitHub gives to the headings.
     */
    private static Set<String> anchorsOf(Path guide) {
        return HEADING.matcher(textOf(guide)).results()
                .map(heading -> heading.group(1).strip().toLowerCase(Locale.ROOT)
                        .replaceAll("[^\\p{L}\\p{N} _-]", "").replace(' ', '-'))
                .collect(Collectors.toSet());
    }

    private static String textOf(Path guide) {
        try {
            return CODE.matcher(Files.readString(guide)).replaceAll("");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
