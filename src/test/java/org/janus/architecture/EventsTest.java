package org.janus.architecture;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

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

    @BeforeAll
    static void readGuide() throws IOException {
        guide = Files.readString(Path.of("docs/EVENTS.md"));
    }

    static Stream<String> types() {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus").stream()
                .filter(type -> type.isAssignableTo(DomainEvent.class) && !type.isInterface())
                .flatMap(type -> Arrays.stream(Change.values()).map(change -> create(type.reflect(), change).type()))
                .distinct()
                .filter(type -> !type.equals(NEVER_HAPPENS));
    }

    private static DomainEvent create(Class<?> event, Change change) {
        Constructor<?> constructor = event.getDeclaredConstructors()[0];
        Object[] arguments = Arrays.stream(constructor.getParameterTypes())
                .map(type -> type == Change.class ? change : null)
                .toArray();
        try {
            return (DomainEvent) constructor.newInstance(arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @ParameterizedTest
    @MethodSource("types")
    @DisplayName("are described for who reads them")
    void areDescribed(String type) {
        assertThat(guide).contains("| `org.janus." + type + "`");
    }
}
