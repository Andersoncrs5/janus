package org.janus.shared.domain.retention;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * How long something stays.
 *
 * @param deletesOld whether it ever goes away
 * @param keepFor    how long it stays before that
 */
public record Retention(boolean deletesOld, Duration keepFor) {

    public static Retention of(Duration keepFor) {
        return new Retention(true, keepFor);
    }

    /**
     * @return what is older than this goes away. Nothing when all of it stays
     */
    public Optional<OffsetDateTime> limit(OffsetDateTime now) {
        return deletesOld ? Optional.of(now.minus(keepFor)) : Optional.empty();
    }
}
