package org.janus.modules.job.domain.event;

import org.janus.shared.domain.event.InternalEvent;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * @param reason    for operators
 * @param runsAgain when Janus tries it again because it failed, {@code null} when it does not
 */
public record JobFailed(String job, UUID runId, String reason, @Nullable OffsetDateTime runsAgain) implements InternalEvent {

    @Override
    public String type() {
        return "job.failed";
    }

    @Override
    public String subject() {
        return job;
    }
}
