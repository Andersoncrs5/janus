package org.janus.modules.job.application.dto;

import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * @param startedBy {@code null} when it was time
 * @param report    what the job did, or why it failed
 * @param traceId   finds the run in the logs and in the traces, when it is over
 */
public record JobRunDTO(
        UUID id,
        String job,
        RunTrigger trigger,
        StartedBy startedBy,
        String instance,
        RunStatus status,
        String report,
        OffsetDateTime startedAt,
        OffsetDateTime finishedAt,
        String traceId
) {

    public record StartedBy(Actor.Type type, UUID id) {
    }

    public static JobRunDTO of(JobRun run) {
        Actor actor = run.startedBy();
        return new JobRunDTO(run.id(), run.job(), run.trigger(),
                actor == null ? null : new StartedBy(actor.type(), actor.id()), run.instance(), run.status(),
                run.report(), run.startedAt(), run.finishedAt(), RequestTrace.idOf(run.traceparent()));
    }
}
