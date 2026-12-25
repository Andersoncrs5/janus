package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The ids of Janus in what other systems write, which may be anything.
 */
public final class Ids {

    private Ids() {
    }

    public static Optional<UUID> read(@Nullable Object text) {
        try {
            return Optional.ofNullable(text).map(Object::toString).map(UUID::fromString);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
