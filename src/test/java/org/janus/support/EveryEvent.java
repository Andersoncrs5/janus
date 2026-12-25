package org.janus.support;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;

import static java.util.Comparator.comparingInt;

/**
 * The events that Janus has, so that a test notices when a new one is missing somewhere.
 */
public final class EveryEvent {

    /**
     * Nobody changes an assignment: it is removed, and made again.
     */
    private static final Set<String> NEVER_HAPPEN = Set.of("user-role.updated", "group-member.updated");

    private EveryEvent() {
    }

    public static Stream<String> typesOf(Class<? extends DomainEvent> events) {
        return of(events).map(DomainEvent::type).distinct();
    }

    /**
     * @return one of each type, which says nothing
     */
    public static Stream<DomainEvent> of(Class<? extends DomainEvent> events) {
        return new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("org.janus").stream()
                .filter(type -> type.isAssignableTo(events) && !type.isInterface())
                .flatMap(type -> Arrays.stream(Change.values()).map(change -> create(type.reflect(), change)))
                .filter(event -> !NEVER_HAPPEN.contains(event.type()));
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
        if (type == long.class) {
            return 0L;
        }
        return type == Change.class ? change : null;
    }
}
