package org.janus.modules.job.adapter.out.persistence;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.job.JobSamples;
import org.janus.modules.job.application.dto.JobHistoryFilterDTO;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.filter.TextMatch;
import org.janus.shared.domain.page.Page;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.list;

@QuarkusTest
@TestTransaction
@Tag("integration")
@DisplayName("Tables of the jobs")
class JobRepositoriesJdbcTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T00:00:00Z");

    @Inject
    JobRepository jobs;

    @Inject
    JobRunRepository runs;

    @Test
    @DisplayName("keep how a job stands")
    void state() {
        JobState clean = JobSamples.state("clean", NOW);
        JobState changed = clean.toBuilder().cron(null).isCustomized(true).isEnabled(false).nextRunAt(null)
                .description("Cleans").failures(2).build();

        jobs.save(clean);
        assertThat(jobs.find("clean")).contains(clean);
        jobs.save(changed);
        assertThat(jobs.find("clean")).contains(changed);
        assertThat(jobs.findForUpdate("clean")).contains(changed);
        assertThat(jobs.findAll(Set.of("clean", "cook"))).containsExactly(changed);
        assertThat(jobs.find("cook")).isEmpty();
    }

    @Test
    @DisplayName("find the job that waits for longer")
    void due() {
        jobs.save(JobSamples.state("due", NOW.minusHours(1)));
        jobs.save(JobSamples.state("long-due", NOW.minusHours(2)));
        jobs.save(JobSamples.state("later", NOW.plusSeconds(1)));
        jobs.save(JobSamples.state("paused", NOW.minusHours(3)).toBuilder().isEnabled(false).build());
        jobs.save(JobSamples.state("running", NOW.minusHours(3)));
        runs.start(JobSamples.run("running", NOW));
        jobs.save(JobSamples.state("unknown", NOW.minusHours(3)));
        Set<String> known = Set.of("due", "long-due", "later", "paused", "running");

        assertThat(jobs.findDueForUpdate(known, NOW)).get().returns("long-due", JobState::name);
        jobs.save(JobSamples.state("long-due", NOW.plusDays(1)));
        assertThat(jobs.findDueForUpdate(known, NOW)).get().returns("due", JobState::name);
        jobs.save(JobSamples.state("due", NOW.plusDays(1)));
        assertThat(jobs.findDueForUpdate(known, NOW)).isEmpty();
    }

    @Test
    @DisplayName("let a job run once at a time, and keep what became of it")
    void run() {
        JobRun run = JobSamples.run("clean", NOW).toBuilder()
                .trigger(RunTrigger.OPERATOR).startedBy(new Actor(Actor.Type.USER, UUID.randomUUID(), null)).build();

        assertThat(runs.start(run)).isTrue();
        assertThat(runs.start(JobSamples.run("clean", NOW))).isFalse();
        assertThat(runs.start(JobSamples.run("cook", NOW))).isTrue();
        assertThat(runs.findById(run.id())).contains(run);

        JobRun done = run.toBuilder().status(RunStatus.SUCCEEDED).report("Clean").finishedAt(NOW.plusSeconds(3))
                .traceparent("00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01").build();
        runs.finish(done);
        assertThat(runs.findById(run.id())).contains(done);
        assertThat(runs.start(JobSamples.run("clean", NOW.plusHours(1)))).isTrue();
    }

    @Test
    @DisplayName("know which instances are gone, whose jobs may run again")
    void lost() {
        JobRun gone = JobSamples.run("clean", NOW.minusMinutes(10));
        JobRun alive = JobSamples.run("cook", NOW.minusMinutes(10));
        runs.start(gone);
        runs.start(alive);
        runs.see(Set.of(alive.id()), NOW);

        assertThat(runs.lose(NOW.minusMinutes(2), NOW, "gone")).extracting(JobRun::id).containsExactly(gone.id());

        assertThat(runs.findById(gone.id())).get()
                .returns(RunStatus.LOST, JobRun::status).returns("gone", JobRun::report)
                .returns(NOW, JobRun::finishedAt);
        runs.finish(gone.toBuilder().status(RunStatus.SUCCEEDED).report("Clean").finishedAt(NOW).build());
        assertThat(runs.findById(gone.id())).get().returns(RunStatus.LOST, JobRun::status);
        assertThat(runs.findById(alive.id())).get().returns(RunStatus.RUNNING, JobRun::status);
    }

    @Test
    @DisplayName("know the last run of each job")
    void last() {
        JobRun first = JobSamples.run("clean", NOW).toBuilder().status(RunStatus.FAILED).build();
        JobRun second = JobSamples.run("clean", NOW.plusDays(1));
        JobRun cook = JobSamples.run("cook", NOW);
        List.of(first, second, cook).forEach(runs::start);

        assertThat(runs.findLast(Set.of("clean", "cook"))).extracting(JobRun::id)
                .containsExactlyInAnyOrder(second.id(), cook.id());
    }

    @Test
    @DisplayName("list the runs of a job, the last ones first")
    void history() {
        JobRun first = JobSamples.run("clean", NOW).toBuilder().status(RunStatus.FAILED).build();
        JobRun second = JobSamples.run("clean", NOW.plusDays(1));
        JobRun cook = JobSamples.run("cook", NOW);
        List.of(first, second, cook).forEach(runs::start);
        JobRunFilterDTO filter = new JobRunFilterDTO();

        assertThat(runs.findAll("clean", filter))
                .returns(2L, Page::getTotalElements)
                .extracting(Page::getContent, list(JobRun.class))
                .extracting(JobRun::id).containsExactly(second.id(), first.id());

        filter.setStatus(RunStatus.FAILED);
        assertThat(runs.findAll("clean", filter).getContent()).extracting(JobRun::id).containsExactly(first.id());

        JobHistoryFilterDTO all = new JobHistoryFilterDTO();
        assertThat(runs.findAll(all).getContent()).extracting(JobRun::id)
                .contains(first.id(), second.id(), cook.id());
        all.setJob("coo");
        all.setJobMatch(TextMatch.STARTS_WITH);
        assertThat(runs.findAll(all).getContent()).extracting(JobRun::id).containsExactly(cook.id());
    }
}
