package org.janus.modules.job.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.job.JobSamples;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.job.domain.event.JobFailed;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.properties.CronJobProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("JobArchive")
class JobArchiveTest {

    @Mock
    JobRunRepository runs;

    @Mock
    JobRepository jobs;

    @Mock
    Event<DomainEvent> events;

    @Captor
    ArgumentCaptor<JobState> saved;

    @Captor
    ArgumentCaptor<JobFailed> told;

    TestClock clock = new TestClock();
    JobArchive archive;

    @BeforeEach
    void setUp() {
        archive = new JobArchive(runs, jobs, events,
                ConfigMappings.of(CronJobProperties.class, Map.of("janus.cron-jobs.retries", "2")), clock);
    }

    private JobRun over(RunStatus status) {
        return JobSamples.run("clean", clock.now()).toBuilder().status(status).report("why").build();
    }

    private void stands(int failures) {
        when(jobs.findForUpdate("clean")).thenReturn(Optional.of(
                JobSamples.state("clean", clock.now().plusDays(1)).toBuilder().failures(failures).build()));
    }

    @Test
    @DisplayName("keeps what a job did")
    void keeps() {
        stands(0);
        JobRun run = over(RunStatus.SUCCEEDED);

        assertThat(archive.finish(run, true)).isFalse();

        verify(runs).finish(run);
        verify(jobs, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("forgets how often a job failed as soon as it works")
    void recovers() {
        stands(2);

        archive.finish(over(RunStatus.SUCCEEDED), true);

        verify(jobs).save(saved.capture());
        assertThat(saved.getValue().failures()).isZero();
    }

    @Test
    @DisplayName("lets a job that failed run again soon, and says so")
    void failed() {
        stands(0);
        JobRun run = over(RunStatus.FAILED);

        assertThat(archive.finish(run, true)).isTrue();

        InOrder order = inOrder(runs, jobs, events);
        order.verify(runs).finish(run);
        order.verify(jobs).findForUpdate("clean");
        order.verify(jobs).save(saved.capture());
        order.verify(events).fire(told.capture());
        assertThat(saved.getValue().failures()).isEqualTo(1);
        assertThat(saved.getValue().nextRunAt()).isBefore(clock.now().plusMinutes(2));
        assertThat(told.getValue()).isEqualTo(
                new JobFailed("clean", run.id(), "why", saved.getValue().nextRunAt()));
    }

    @Test
    @DisplayName("gives a job up after the last attempt, until it is time again")
    void givesUp() {
        stands(2);
        JobRun run = over(RunStatus.FAILED);

        assertThat(archive.finish(run, true)).isFalse();

        verify(jobs).save(saved.capture());
        assertThat(saved.getValue()).returns(0, JobState::failures)
                .returns(clock.now().plusDays(1), JobState::nextRunAt);
        verify(events).fire(new JobFailed("clean", run.id(), "why", null));
    }

    @Test
    @DisplayName("does not try again what somebody has to look at")
    void needsSomebody() {
        JobRun run = over(RunStatus.FAILED);

        assertThat(archive.finish(run, false)).isFalse();

        verify(jobs, never()).save(any());
        verify(events).fire(new JobFailed("clean", run.id(), "why", null));
    }

    @ParameterizedTest
    @EnumSource(value = RunStatus.class, names = {"SUCCEEDED", "FAILED"})
    @DisplayName("leaves the schedule alone when an operator started the job, who sees how it ends")
    void byOperator(RunStatus status) {
        archive.finish(over(status).toBuilder().trigger(RunTrigger.OPERATOR).build(), true);

        verifyNoInteractions(jobs);
    }

    @Test
    @DisplayName("gives up the runs of an instance that is gone, and lets the jobs run again soon")
    void lost() {
        stands(0);
        JobRun run = JobSamples.run("clean", clock.now().minusHours(1));
        when(runs.lose(clock.now().minusMinutes(2), clock.now(), "The instance that ran it is gone"))
                .thenReturn(List.of(run));

        archive.loseTheOnesOfTheGone();

        verify(jobs).save(saved.capture());
        verify(events).fire(new JobFailed("clean", run.id(), "The instance that ran it is gone",
                saved.getValue().nextRunAt()));
    }
}
