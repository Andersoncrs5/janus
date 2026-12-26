package org.janus.modules.job.domain;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.shared.domain.retry.DoublingDelay;

import java.time.Duration;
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
 * @param failures     how often it failed since it was time. It runs again soon while there are any
 */
@Builder(toBuilder = true)
public record JobState(
        String name,
        String description,
        @Nullable String cron,
        boolean isCustomized,
        boolean isEnabled,
        @Nullable OffsetDateTime nextRunAt,
        int failures
) {

    private static final DoublingDelay PAUSE = new DoublingDelay(Duration.ofMinutes(1), Duration.ofHours(1));

    /**
     * @return the same job, which runs the next time after the given one
     */
    public JobState nextAfter(OffsetDateTime time, ZoneId zone) {
        return toBuilder().nextRunAt(runsByItself() ? CronSchedule.of(cron).next(time, zone) : null).failures(0)
                .build();
    }

    /**
     * @return the same job, which runs now. Nobody knows yet whether it fails again
     */
    public JobState startedAt(OffsetDateTime time, ZoneId zone) {
        return nextAfter(time, zone).toBuilder().failures(failures).build();
    }

    /**
     * @param retries how often it runs again before it waits for its schedule
     * @return the same job, which runs again soon, unless it did too often
     */
    public JobState afterFailure(OffsetDateTime now, int retries) {
        if (!runsByItself() || failures >= retries) {
            return afterSuccess();
        }
        OffsetDateTime again = now.plus(PAUSE.spreadAfter(failures + 1));
        boolean soonAnyway = nextRunAt != null && nextRunAt.isBefore(again);
        return toBuilder().nextRunAt(soonAnyway ? nextRunAt : again).failures(failures + 1).build();
    }

    public JobState afterSuccess() {
        return toBuilder().failures(0).build();
    }

    public boolean isRetry() {
        return failures > 0;
    }

    private boolean runsByItself() {
        return isEnabled && cron != null;
    }
}
