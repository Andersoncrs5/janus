package org.janus.shared.domain.event;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Knows how the records of a kind look now, so that other systems get it together with what happened to one.
 *
 * @param kind   of the events: the part of their type before the dot
 * @param finder finds the record by the subject of an event. Empty means that it is gone
 */
public record StateSource(String kind, Function<String, Optional<?>> finder) {

    public static StateSource of(String kind, Function<UUID, Optional<?>> finder) {
        return new StateSource(kind, subject -> finder.apply(UUID.fromString(subject)));
    }

    public Optional<?> find(String subject) {
        return finder.apply(subject);
    }
}
