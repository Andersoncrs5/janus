package org.janus.architecture;

import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.InternalEvent;
import org.janus.support.EveryEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Other systems depend on the names of the events, so docs/EVENTS.md has all of them.
 */
@Tag("unit")
@Tag("contract")
@DisplayName("Events")
class EventsTest {

    private static String guide;
    private static String settings;

    @BeforeAll
    static void readGuide() throws IOException {
        guide = Files.readString(Path.of("docs/EVENTS.md"));
        settings = Files.readString(Path.of("src/main/resources/application.yaml"));
    }

    static Stream<String> types() {
        return EveryEvent.typesOf(DomainEvent.class);
    }

    @ParameterizedTest
    @MethodSource("types")
    @DisplayName("are described for who reads them")
    void areDescribed(String type) {
        assertThat(guide).contains("| `org.janus." + type + "`");
    }

    static Stream<String> kinds() {
        Set<String> internal = EveryEvent.typesOf(InternalEvent.class).collect(Collectors.toSet());
        return types()
                .filter(type -> !internal.contains(type))
                .map(type -> type.substring(0, type.indexOf('.')))
                .distinct();
    }

    @ParameterizedTest
    @MethodSource("kinds")
    @DisplayName("have a topic for each kind, which the operator may rename or turn off")
    void haveATopic(String kind) {
        String variable = "EVENTS_" + kind.replace('-', '_').toUpperCase(Locale.ROOT);

        assertThat(settings).containsPattern("\n      " + kind + ":\n"
                + "        enabled: \\$\\{" + variable + "_ENABLED:(true|false)}\n"
                + "        name: \\$\\{" + variable + "_TOPIC:janus\\." + kind + "}\n");
    }
}
