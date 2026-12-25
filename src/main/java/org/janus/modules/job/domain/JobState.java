package org.janus.modules.job.domain;

import jakarta.annotation.Nullable;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * How a job stands.
 *
 * @param cron         when it runs, {@code null} when only operators start it
 * @param isCustomized whether an operator chose the schedule, so that the settings do not count anymore
 * @param isEnabled    whether it runs by itself. Operators may start it anyway
 * @param nextRunAt    {@code null} when nobody knows. It is in the past when nobody ran it yet, such as after all
 *                     instances were out
 */
@Builder(toBuilder = true)
public record JobState(
        String name,
        String description,
        @Nullable String cron,
        boolean isCustomized,
        boolean isEnabled,
        @Nullable OffsetDateTime nextRunAt
) {

    /**
     * @return the same job, which runs the next time after the given one
     */
    public JobState nextAfter(OffsetDateTime time, ZoneId zone) {
        boolean runsByItself = isEnabled && cron != null;
        return toBuilder().nextRunAt(runsByItself ? CronSchedule.of(cron).next(time, zone) : null).build();
    }
}
