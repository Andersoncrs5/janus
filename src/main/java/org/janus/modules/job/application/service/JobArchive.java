package org.janus.modules.job.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.event.JobFailed;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Keeps what became of the runs.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class JobArchive {

    /**
     * An instance shows many signs of life meanwhile, unless it is gone.
     */
    private static final Duration PATIENCE = Duration.ofMinutes(2);
    private static final String GONE = "The instance that ran it is gone";

    private final JobRunRepository runs;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @ResultTransaction
    public void finish(JobRun run) {
        runs.finish(run);
        if (run.status() == RunStatus.FAILED) {
            events.fire(new JobFailed(run.job(), run.id(), run.report()));
        }
    }

    /**
     * Otherwise their jobs would never run again.
     */
    @ResultTransaction
    public void loseTheOnesOfTheGone() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        runs.lose(now.minus(PATIENCE), now, GONE)
                .forEach(run -> events.fire(new JobFailed(run.job(), run.id(), GONE)));
    }
}
