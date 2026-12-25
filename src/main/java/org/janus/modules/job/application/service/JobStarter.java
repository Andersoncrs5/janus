package org.janus.modules.job.application.service;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.job.domain.event.JobRequested;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.CronJobProperties;
import org.janus.shared.infrastructure.web.CurrentProvenance;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Decides which instance runs a job.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class JobStarter {

    private final JobCatalog catalog;
    private final JobRepository jobs;
    private final JobRunRepository runs;
    private final CurrentProvenance provenance;
    private final Event<DomainEvent> events;
    private final CronJobProperties properties;
    private final Clock clock;

    /**
     * @return the run of a job that is due, which is for this instance. Nothing when there is none
     */
    @ResultTransaction
    public Optional<JobRun> startNext() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return jobs.findDueForUpdate(catalog.names(), now).flatMap(job -> {
            jobs.save(job.startedAt(now, properties.timeZone()));
            return start(job.name(), job.isRetry() ? RunTrigger.RETRY : RunTrigger.SCHEDULE, null);
        });
    }

    /**
     * @return the run, which is for this instance
     */
    @ResultTransaction
    public Result<JobRun> startNow(String name) {
        if (catalog.find(name).isEmpty()) {
            return Result.notFound("There is no job " + name);
        }
        return start(name, RunTrigger.OPERATOR, Actor.of(provenance.get()))
                .map(run -> {
                    events.fire(new JobRequested(name, run.id()));
                    return Result.<JobRun>accepted().withData(run);
                })
                .orElseGet(() -> Result.conflict("The job is running"));
    }

    private Optional<JobRun> start(String job, RunTrigger trigger, @Nullable Actor startedBy) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        JobRun run = JobRun.builder().id(UUID.randomUUID()).job(job).trigger(trigger).startedBy(startedBy)
                .instance(properties.instance()).status(RunStatus.RUNNING).startedAt(now).lastSeenAt(now).build();
        return runs.start(run) ? Optional.of(run) : Optional.empty();
    }
}
