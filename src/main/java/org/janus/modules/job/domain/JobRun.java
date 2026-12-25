package org.janus.modules.job.domain;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.shared.domain.client.Actor;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One time that a job ran.
 *
 * @param startedBy   the operator who wanted it, {@code null} when it was time
 * @param report      what it did, or why it failed
 * @param lastSeenAt  when the instance last said that it still runs the job
 * @param traceparent where its trace is, when it is over
 */
@Builder(toBuilder = true)
public record JobRun(
        UUID id,
        String job,
        RunTrigger trigger,
        @Nullable Actor startedBy,
        String instance,
        RunStatus status,
        @Nullable String report,
        OffsetDateTime startedAt,
        OffsetDateTime lastSeenAt,
        @Nullable OffsetDateTime finishedAt,
        @Nullable String traceparent
) {
}
