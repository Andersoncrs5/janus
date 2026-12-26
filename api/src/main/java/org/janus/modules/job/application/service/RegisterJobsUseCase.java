package org.janus.modules.job.application.service;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.domain.CronSchedule;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.port.in.IRegisterJobsUseCase;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.shared.domain.job.Job;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.CronJobProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;

@ApplicationScoped
@RequiredArgsConstructor
public class RegisterJobsUseCase implements IRegisterJobsUseCase {

    private final JobCatalog catalog;
    private final JobRepository repository;
    private final CronJobProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public void execute() {
        catalog.all().forEach(job -> {
            JobState before = repository.findForUpdate(job.name()).orElse(null);
            JobState after = before == null ? firstStateOf(job) : follow(before, job);
            if (!after.equals(before)) {
                repository.save(after);
            }
        });
    }

    private JobState firstStateOf(Job job) {
        return next(JobState.builder().name(job.name()).description(job.description()).cron(cronOf(job))
                .isEnabled(true).build());
    }

    private JobState follow(JobState before, Job job) {
        JobState described = before.toBuilder().description(job.description()).build();
        String cron = cronOf(job);
        return before.isCustomized() || Objects.equals(before.cron(), cron)
                ? described
                : next(described.toBuilder().cron(cron).build());
    }

    private JobState next(JobState state) {
        return state.nextAfter(OffsetDateTime.now(clock), properties.timeZone());
    }

    private @Nullable String cronOf(Job job) {
        String cron = properties.schedules().get(job.name());
        if (cron != null) {
            try {
                CronSchedule.of(cron);
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("janus.cron-jobs.schedules." + job.name() + " " + e.getMessage(), e);
            }
        }
        return cron;
    }
}
