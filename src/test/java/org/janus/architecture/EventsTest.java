package org.janus.architecture;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.InternalEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.Comparator.comparingInt;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Other systems depend on the names of the events, so docs/EVENTS.md has all of them.
 */
@DisplayName("Events")
class EventsTest {

    /**
     * Nobody changes an assignment: it is removed, and made again.
     */
    private static final String NEVER_HAPPENS = "user-role.updated";

    private static String guide;
    private static String settings;

    @BeforeAll
    static void readGuide() throws IOException {
        guide = Files.readString(Path.of("docs/EVENTS.md"));
        settings = Files.readString(Path.of("src/main/resources/application.yaml"));
    }

    static Stream<String> types() {
        return typesOf(DomainEvent.class);
    }

    static Stream<String> typesOf(Class<? extends DomainEvent> events) {
        return events(events).map(DomainEvent::type).distinct();
    }

    /**
     * @return one of each type, which says nothing
     */
    static Stream<DomainEvent> events(Class<? extends DomainEvent> events) {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus").stream()
                .filter(type -> type.isAssignableTo(events) && !type.isInterface())
                .flatMap(type -> Arrays.stream(Change.values()).map(change -> create(type.reflect(), change)))
                .filter(event -> !event.type().equals(NEVER_HAPPENS));
    }

    private static DomainEvent create(Class<?> event, Change change) {
        Constructor<?> constructor = Arrays.stream(event.getDeclaredConstructors())
                .max(comparingInt(Constructor::getParameterCount)).orElseThrow();
        Object[] arguments = Arrays.stream(constructor.getParameterTypes())
                .map(type -> valueOf(type, change))
                .toArray();
        try {
            return (DomainEvent) constructor.newInstance(arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable Object valueOf(Class<?> type, Change change) {
        if (type == boolean.class) {
            return false;
        }
        return type == Change.class ? change : null;
    }

    @ParameterizedTest
    @MethodSource("types")
    @DisplayName("are described for who reads them")
    void areDescribed(String type) {
        assertThat(guide).contains("| `org.janus." + type + "`");
    }

    static Stream<String> kinds() {
        Set<String> internal = typesOf(InternalEvent.class).collect(Collectors.toSet());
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
