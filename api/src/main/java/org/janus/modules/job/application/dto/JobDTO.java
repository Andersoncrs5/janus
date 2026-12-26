package org.janus.modules.job.application.dto;

import jakarta.annotation.Nullable;
import org.janus.modules.job.domain.JobOverview;
import org.janus.modules.job.domain.JobState;

import java.time.OffsetDateTime;

/**
 * @param cron         when it runs, {@code null} when only operators start it
 * @param isCustomized whether an operator chose the schedule, so that the settings do not count
 * @param isEnabled    whether it runs by itself
 * @param failures     how often it failed since it was time. While there are any it runs again soon
 */
public record JobDTO(
        String name,
        String description,
        String cron,
        boolean isCustomized,
        boolean isEnabled,
        OffsetDateTime nextRunAt,
        int failures,
        JobRunDTO lastRun
) {

    public static JobDTO of(JobOverview overview) {
        return of(overview.job(), overview.lastRun() == null ? null : JobRunDTO.of(overview.lastRun()));
    }

    /**
     * Without the last run, for who changes the job.
     */
    public static JobDTO of(JobState job) {
        return of(job, null);
    }

    private static JobDTO of(JobState job, @Nullable JobRunDTO lastRun) {
        return new JobDTO(job.name(), job.description(), job.cron(), job.isCustomized(), job.isEnabled(),
                job.nextRunAt(), job.failures(), lastRun);
    }
}
