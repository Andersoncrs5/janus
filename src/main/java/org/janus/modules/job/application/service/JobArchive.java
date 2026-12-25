package org.janus.modules.job.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.job.domain.event.JobFailed;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.CronJobProperties;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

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
    private final JobRepository jobs;
    private final Event<DomainEvent> events;
    private final CronJobProperties properties;
    private final Clock clock;

    /**
     * @param mayRecover whether it makes sense to try again
     * @return whether the job runs again soon because it failed
     */
    @ResultTransaction
    public boolean finish(JobRun run, boolean mayRecover) {
        runs.finish(run);
        if (run.status() == RunStatus.FAILED) {
            return fail(run, run.report(), mayRecover);
        }
        findJobOf(run).filter(JobState::isRetry).ifPresent(job -> jobs.save(job.afterSuccess()));
        return false;
    }

    /**
     * Otherwise their jobs would never run again.
     */
    @ResultTransaction
    public void loseTheOnesOfTheGone() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        runs.lose(now.minus(PATIENCE), now, GONE).forEach(run -> fail(run, GONE, true));
    }

    private boolean fail(JobRun run, String reason, boolean mayRecover) {
        OffsetDateTime runsAgain = mayRecover ? findJobOf(run).map(this::tryAgain).orElse(null) : null;
        events.fire(new JobFailed(run.job(), run.id(), reason, runsAgain));
        return runsAgain != null;
    }

    private @Nullable OffsetDateTime tryAgain(JobState job) {
        JobState after = job.afterFailure(OffsetDateTime.now(clock), properties.retries());
        if (!after.equals(job)) {
            jobs.save(after);
        }
        return after.isRetry() ? after.nextRunAt() : null;
    }

    /**
     * An operator who started a job sees how it ends, and decides what comes next.
     */
    private Optional<JobState> findJobOf(JobRun run) {
        return run.trigger() == RunTrigger.OPERATOR ? Optional.empty() : jobs.findForUpdate(run.job());
    }
}
