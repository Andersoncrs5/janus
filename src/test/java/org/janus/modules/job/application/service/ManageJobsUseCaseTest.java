package org.janus.modules.job.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.job.JobSamples;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.domain.JobOverview;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.event.JobUpdated;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.background.Background;
import org.janus.shared.infrastructure.properties.CronJobProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.Snapshots;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.list;
import static org.janus.modules.job.JobSamples.job;
import static org.janus.modules.job.JobSamples.state;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageJobsUseCase")
class ManageJobsUseCaseTest {

    private static final String CONFIGURED = "0 20 3 * * ?";

    @Mock
    JobRepository jobs;

    @Mock
    JobRunRepository runs;

    @Mock
    JobStarter starter;

    @Mock
    JobRunner runner;

    @Mock
    Background background;

    @Mock
    Event<DomainEvent> events;

    @Captor
    ArgumentCaptor<JobState> saved;

    TestClock clock = new TestClock();
    ManageJobsUseCase useCase;
    JobState clean = state("clean", clock.now().plusHours(1));

    @BeforeEach
    void setUp() {
        CronJobProperties properties = ConfigMappings.of(CronJobProperties.class,
                Map.of("janus.cron-jobs.schedules.clean", CONFIGURED));
        useCase = new ManageJobsUseCase(new JobCatalog(List.of(job("clean", () -> JobReport.done("Clean")))), jobs,
                runs, starter, runner, background, Snapshots.changeFinder(), events, properties, clock);
    }

    private JobState saved(FieldChange... changes) {
        verify(jobs).save(saved.capture());
        JobState job = saved.getValue();
        verify(events).fire(new JobUpdated("clean", job.cron(), job.isEnabled(), List.of(changes)));
        return job;
    }

    @Nested
    @DisplayName("shows")
    class Shows {

        @Test
        @DisplayName("every job with its last run")
        void all() {
            JobRun last = JobSamples.run("clean", clock.now());
            when(jobs.findAll(Set.of("clean"))).thenReturn(List.of(clean));
            when(runs.findLast(Set.of("clean"))).thenReturn(List.of(last));

            assertThat(useCase.findAll()).containsExactly(new JobOverview(clean, last));
        }

        @Test
        @DisplayName("one job, which may never have run")
        void one() {
            when(jobs.findAll(Set.of("clean"))).thenReturn(List.of(clean));
            when(runs.findLast(Set.of("clean"))).thenReturn(List.of());

            assertThat(useCase.findByName("clean").getData()).isEqualTo(new JobOverview(clean, null));
        }

        @Test
        @DisplayName("the runs of a job, and not the ones of another")
        void run() {
            JobRun run = JobSamples.run("clean", clock.now());
            when(runs.findById(run.id())).thenReturn(Optional.of(run));

            assertThat(useCase.findRun("clean", run.id()).getData()).isEqualTo(run);
            assertThat(useCase.findRun("cook", run.id())).returns(404, Result::getStatus);
        }

        @Test
        @DisplayName("nothing about a job that Janus does not have")
        void unknown() {
            assertThat(List.of(useCase.findByName("cook"), useCase.findRuns("cook", new JobRunFilterDTO()),
                    useCase.reschedule("cook", CONFIGURED), useCase.resetSchedule("cook"), useCase.pause("cook"),
                    useCase.resume("cook")))
                    .allSatisfy(result -> assertThat(result)
                            .returns(404, Result::getStatus).returns("There is no job cook", Result::getError));
            verifyNoInteractions(jobs, runs);
        }
    }

    @Test
    @DisplayName("starts a job, and does not wait for it")
    void run() {
        JobRun run = JobSamples.run("clean", clock.now());
        ArgumentCaptor<Runnable> work = ArgumentCaptor.captor();
        when(starter.startNow("clean")).thenReturn(Result.<JobRun>accepted().withData(run));

        assertThat(useCase.run("clean")).returns(run, Result::getData).returns(202, Result::getStatus);

        verify(background).run(work.capture());
        verifyNoInteractions(runner);
        work.getValue().run();
        verify(runner).run(run);
    }

    @Test
    @DisplayName("runs nothing when the job runs already")
    void running() {
        when(starter.startNow("clean")).thenReturn(Result.conflict("The job is running"));

        assertThat(useCase.run("clean").getStatus()).isEqualTo(409);

        verifyNoInteractions(background);
    }

    @Nested
    @DisplayName("lets operators decide when a job runs")
    class Changes {

        @Test
        @DisplayName("with a schedule of their own, whatever the settings say")
        void reschedule() {
            when(jobs.findForUpdate("clean")).thenReturn(Optional.of(clean));

            JobState changed = useCase.reschedule("clean", "0 0 5 * * ?").getData();

            assertThat(saved(
                    new FieldChange("cron", CONFIGURED, "0 0 5 * * ?"), new FieldChange("isCustomized", false, true)))
                    .isEqualTo(changed)
                    .returns("0 0 5 * * ?", JobState::cron)
                    .returns(true, JobState::isCustomized)
                    .returns(OffsetDateTime.parse("2030-01-01T05:00:00Z"), JobState::nextRunAt);
        }

        @Test
        @DisplayName("but not with something that is no schedule")
        void wrong() {
            assertThat(useCase.reschedule("clean", "tonight")).returns(400, Result::getStatus)
                    .extracting(Result::getFieldErrors, list(FieldError.class))
                    .singleElement().returns("cron", FieldError::field)
                    .extracting(FieldError::message).asString().startsWith("must be a cron expression");
            verifyNoInteractions(jobs, events);
        }

        @Test
        @DisplayName("with the one of the settings again")
        void reset() {
            when(jobs.findForUpdate("clean")).thenReturn(Optional.of(
                    clean.toBuilder().cron("0 0 5 * * ?").isCustomized(true).build()));

            useCase.resetSchedule("clean");

            assertThat(saved(
                    new FieldChange("cron", "0 0 5 * * ?", CONFIGURED), new FieldChange("isCustomized", true, false)))
                    .returns(CONFIGURED, JobState::cron)
                    .returns(false, JobState::isCustomized)
                    .returns(OffsetDateTime.parse("2030-01-01T03:20:00Z"), JobState::nextRunAt);
        }

        @Test
        @DisplayName("not until they say so")
        void pause() {
            when(jobs.findForUpdate("clean")).thenReturn(Optional.of(clean));

            useCase.pause("clean");

            assertThat(saved(new FieldChange("isEnabled", true, false)))
                    .returns(false, JobState::isEnabled).returns(null, JobState::nextRunAt);
        }

        @Test
        @DisplayName("from now on again")
        void resume() {
            when(jobs.findForUpdate("clean")).thenReturn(Optional.of(
                    clean.toBuilder().isEnabled(false).nextRunAt(null).build()));

            useCase.resume("clean");

            assertThat(saved(new FieldChange("isEnabled", false, true)))
                    .returns(true, JobState::isEnabled)
                    .returns(OffsetDateTime.parse("2030-01-01T03:20:00Z"), JobState::nextRunAt);
        }

        @Test
        @DisplayName("and tells nobody when nothing changes")
        void nothing() {
            when(jobs.findForUpdate("clean")).thenReturn(Optional.of(clean));

            assertThat(useCase.resume("clean").getData()).isEqualTo(clean);

            verify(jobs, never()).save(any());
            verifyNoInteractions(events);
        }
    }
}
