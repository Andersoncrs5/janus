package org.janus.modules.job.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.application.dto.JobHistoryFilterDTO;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.domain.CronSchedule;
import org.janus.modules.job.domain.JobOverview;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.event.JobUpdated;
import org.janus.modules.job.port.in.IManageJobsUseCase;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.background.Background;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.CronJobProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageJobsUseCase implements IManageJobsUseCase {

    private final JobCatalog catalog;
    private final JobRepository jobs;
    private final JobRunRepository runs;
    private final JobStarter starter;
    private final JobRunner runner;
    private final Background background;
    private final ChangeFinder changes;
    private final Event<DomainEvent> events;
    private final CronJobProperties properties;
    private final Clock clock;

    @Override
    public List<JobOverview> findAll() {
        return overviewOf(catalog.names());
    }

    @Override
    public Result<JobOverview> findByName(String name) {
        return ifKnown(name, () -> Result.ok(overviewOf(Set.of(name)).getFirst()));
    }

    private List<JobOverview> overviewOf(Set<String> names) {
        Map<String, JobRun> last = runs.findLast(names).stream()
                .collect(Collectors.toMap(JobRun::job, Function.identity()));
        return jobs.findAll(names).stream().map(job -> new JobOverview(job, last.get(job.name()))).toList();
    }

    @Override
    public Page<JobRun> findHistory(JobHistoryFilterDTO filter) {
        return runs.findAll(filter);
    }

    @Override
    public Result<Page<JobRun>> findRuns(String name, JobRunFilterDTO filter) {
        return ifKnown(name, () -> Result.ok(runs.findAll(name, filter)));
    }

    @Override
    public Result<JobRun> findRun(String name, UUID id) {
        return runs.findById(id).filter(run -> run.job().equals(name)).map(Result::ok)
                .orElseGet(() -> Result.notFound("Run not found"));
    }

    /**
     * Not a transaction: the run must be in the database before the job goes on.
     */
    @Override
    public Result<JobRun> run(String name) {
        return starter.startNow(name).onSuccess(run -> background.run(() -> runner.run(run)));
    }

    @Override
    @ResultTransaction
    public Result<JobState> reschedule(String name, String cron) {
        try {
            CronSchedule.of(cron);
        } catch (IllegalArgumentException e) {
            return Result.invalid("Invalid schedule", List.of(new FieldError("cron", e.getMessage())));
        }
        return change(name, job -> job.toBuilder().cron(cron).isCustomized(true).build());
    }

    @Override
    @ResultTransaction
    public Result<JobState> resetSchedule(String name) {
        return change(name, job -> job.toBuilder().cron(properties.schedules().get(name)).isCustomized(false).build());
    }

    @Override
    @ResultTransaction
    public Result<JobState> pause(String name) {
        return change(name, job -> job.toBuilder().isEnabled(false).build());
    }

    @Override
    @ResultTransaction
    public Result<JobState> resume(String name) {
        return change(name, job -> job.toBuilder().isEnabled(true).build());
    }

    private Result<JobState> change(String name, UnaryOperator<JobState> change) {
        return ifKnown(name, () -> {
            JobState before = jobs.findForUpdate(name).orElseThrow();
            JobState after = change.apply(before);
            if (after.equals(before)) {
                return Result.ok(before);
            }
            List<FieldChange> differences = changes.between(before, after);
            after = after.nextAfter(OffsetDateTime.now(clock), properties.timeZone());
            jobs.save(after);
            events.fire(new JobUpdated(name, after.cron(), after.isEnabled(), differences));
            return Result.ok(after);
        });
    }

    private <T> Result<T> ifKnown(String name, Supplier<Result<T>> work) {
        return catalog.find(name).isPresent() ? work.get() : Result.notFound("There is no job " + name);
    }
}
