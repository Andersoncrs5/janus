package org.janus.modules.job;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.job.port.in.IRunDueJobsUseCase;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.shared.infrastructure.properties.CronJobProperties;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The scheduler is off in tests, so they say themselves when to look for due jobs.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("Jobs")
class JobsTest extends BaseTest {

    @Inject
    IRunDueJobsUseCase runDueJobs;

    @Inject
    JobRepository jobs;

    @Inject
    JobRunRepository runs;

    @Inject
    CronJobProperties properties;

    @Test
    @DisplayName("are all known since the start, with their schedules")
    void registered() {
        assertThat(jobs.findAll(properties.schedules().keySet()))
                .hasSameSizeAs(properties.schedules().keySet())
                .allSatisfy(job -> assertThat(job)
                        .returns(properties.schedules().get(job.name()), JobState::cron)
                        .returns(true, JobState::isEnabled)
                        .matches(state -> state.nextRunAt().isAfter(OffsetDateTime.now().minusDays(1))));
    }

    @Test
    @DisplayName("run when it is time, once")
    void run() {
        JobState cleaning = jobs.find("delete-old-rows").orElseThrow();
        jobs.save(cleaning.toBuilder().nextRunAt(OffsetDateTime.now().minusHours(1)).build());
        int before = history("delete-old-rows").size();

        runDueJobs.execute();
        runDueJobs.execute();

        JobRun run = await().atMost(Duration.ofSeconds(20)).until(
                () -> history("delete-old-rows").getFirst(), last -> last.status() != RunStatus.RUNNING);
        assertThat(run)
                .returns(RunStatus.SUCCEEDED, JobRun::status)
                .returns(RunTrigger.SCHEDULE, JobRun::trigger)
                .satisfies(done -> assertThat(done.report()).contains("old rows deleted"))
                .satisfies(done -> assertThat(RequestTrace.idOf(done.traceparent())).isNotNull());
        assertThat(history("delete-old-rows")).hasSize(before + 1);
        assertThat(jobs.find("delete-old-rows").orElseThrow().nextRunAt()).isAfter(OffsetDateTime.now());
    }

    private List<JobRun> history(String job) {
        return runs.findAll(job, new JobRunFilterDTO()).getContent();
    }
}
