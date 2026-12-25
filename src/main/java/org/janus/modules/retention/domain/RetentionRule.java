package org.janus.modules.retention.domain;

import lombok.Builder;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retention;

import java.time.Duration;

/**
 * How long a history stays.
 *
 * @param version how many times operators changed it. The settings, which nobody changed, have none
 */
@Builder(toBuilder = true)
public record RetentionRule(History history, boolean deletesOld, int keepForDays, long version) {

    public boolean comesFromOperator() {
        return version > 0;
    }

    public Retention retention() {
        return new Retention(deletesOld, Duration.ofDays(keepForDays));
    }
}
