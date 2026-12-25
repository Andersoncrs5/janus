package org.janus.shared.domain.event;

import jakarta.annotation.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Knows how the records of a kind look now, so that other systems get it together with what happened to one.
 *
 * @param kind   of the events: the part of their type before the dot
 * @param finder finds the record by the subject of an event. Empty means that it is gone
 * @param ids    finds the subjects of all records
 */
public record StateSource(String kind, Function<String, Optional<?>> finder, Ids ids) {

    @FunctionalInterface
    public interface Ids {

        /**
         * @param last where the last part ended, {@code null} for the first one
         * @return the next ones, in a fixed order
         */
        List<UUID> after(@Nullable UUID last, int limit);
    }

    public static StateSource of(String kind, Function<UUID, Optional<?>> finder, Ids ids) {
        return new StateSource(kind, subject -> finder.apply(UUID.fromString(subject)), ids);
    }

    public Optional<?> find(String subject) {
        return finder.apply(subject);
    }
}
