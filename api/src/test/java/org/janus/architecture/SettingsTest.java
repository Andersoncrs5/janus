package org.janus.architecture;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.ConfigMappings.ConfigClass;
import io.smallrye.config.source.yaml.YamlConfigSource;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static java.util.Objects.requireNonNullElse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Whoever runs the application has one place to look at, docs/CONFIGURATION.md, which tells the truth.
 */
@Tag("unit")
@Tag("architecture")
@DisplayName("Settings")
class SettingsTest {

    private static final Pattern VARIABLE = Pattern.compile("\\$\\{([A-Z_]+)[:}]");

    private static String guide;

    @BeforeAll
    static void readGuide() throws IOException {
        guide = Files.readString(Path.of("docs/CONFIGURATION.md")).replaceAll(" *\\| *", "|");
    }

    private static String yaml() throws IOException {
        return Files.readString(Path.of("src/main/resources/application.yaml"));
    }

    static Stream<String> variables() throws IOException {
        return VARIABLE.matcher(yaml()).results().map(found -> found.group(1)).distinct();
    }

    @ParameterizedTest
    @MethodSource("variables")
    @DisplayName("with a variable of their own are described")
    void variables(String name) {
        assertThat(guide).contains("|`" + name + "`|");
    }

    static Stream<Arguments> properties() throws IOException {
        YamlConfigSource application = new YamlConfigSource("application.yaml", yaml());
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus").stream()
                .filter(type -> type.isAnnotatedWith(ConfigMapping.class) && !type.isEquivalentTo(BootstrapProperties.class))
                .flatMap(type -> ConfigClass.configClass(type.reflect()).getProperties().entrySet().stream())
                .filter(property -> !property.getKey().contains("*"))
                .map(property -> arguments(property.getKey(), requireNonNullElse(
                        application.getValue(property.getKey()), requireNonNullElse(property.getValue(), ""))))
                .filter(property -> !VARIABLE.matcher(property.get()[1].toString()).find());
    }

    @ParameterizedTest(name = "{0} = {1}")
    @MethodSource("properties")
    @DisplayName("without a variable of their own are described, with the default that they really have")
    void properties(String name, String value) {
        assertThat(guide).contains("|`" + name + "`|" + (value.isEmpty() ? "" : "`" + value + "`") + "|");
    }

    @Test
    @DisplayName("have a name that somebody reads: a dot in the name of a key puts it in quotes")
    void names() throws IOException {
        assertThat(new YamlConfigSource("application.yaml", yaml()).getPropertyNames())
                .filteredOn(name -> name.contains("\"") && !name.contains(".log.category."))
                .isEmpty();
    }
}
