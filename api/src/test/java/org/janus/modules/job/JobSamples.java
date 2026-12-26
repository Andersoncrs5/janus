package org.janus.modules.job;

import jakarta.annotation.Nullable;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.function.Supplier;

public final class JobSamples {

    private JobSamples() {
    }

    /**
     * A job that says what it did.
     */
    public static Job job(String name, Supplier<JobReport> work) {
        return new Job() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String description() {
                return "Does " + name;
            }

            @Override
            public JobReport run() {
                return work.get();
            }
        };
    }

    public static JobState state(String name, @Nullable OffsetDateTime nextRunAt) {
        return JobState.builder().name(name).description("Does " + name).cron("0 20 3 * * ?").isEnabled(true)
                .nextRunAt(nextRunAt).build();
    }

    public static JobRun run(String job, OffsetDateTime startedAt) {
        return JobRun.builder().id(UUID.randomUUID()).job(job).trigger(RunTrigger.SCHEDULE).instance("janus-0")
                .status(RunStatus.RUNNING).startedAt(startedAt).lastSeenAt(startedAt).build();
    }
}
