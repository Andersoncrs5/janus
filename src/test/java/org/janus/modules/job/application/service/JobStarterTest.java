package org.janus.modules.job.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.job.domain.event.JobRequested;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.CronJobProperties;
import org.janus.shared.infrastructure.web.CurrentProvenance;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.job.JobSamples.job;
import static org.janus.modules.job.JobSamples.state;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("JobStarter")
class JobStarterTest {

    @Mock
    JobRepository jobs;

    @Mock
    JobRunRepository runs;

    @Mock
    Event<DomainEvent> events;

    @Mock
    CurrentProvenance provenance;

    @Captor
    ArgumentCaptor<JobRun> started;

    @Captor
    ArgumentCaptor<JobState> saved;

    @Captor
    ArgumentCaptor<JobRequested> requested;

    TestClock clock = new TestClock();
    JobStarter starter;

    @BeforeEach
    void setUp() {
        CronJobProperties properties =
                ConfigMappings.of(CronJobProperties.class, Map.of("janus.cron-jobs.instance", "janus-0"));
        starter = new JobStarter(new JobCatalog(List.of(job("clean", () -> JobReport.done("Clean")))), jobs, runs,
                provenance, events, properties, clock);
    }

    @Test
    @DisplayName("starts the job that waits for longer, and knows when it is time again")
    void due() {
        JobState due = state("clean", clock.now().minusHours(5));
        when(jobs.findDueForUpdate(Set.of("clean"), clock.now())).thenReturn(Optional.of(due));
        when(runs.start(any())).thenReturn(true);

        JobRun run = starter.startNext().orElseThrow();

        InOrder order = inOrder(jobs, runs);
        order.verify(jobs).findDueForUpdate(Set.of("clean"), clock.now());
        order.verify(jobs).save(saved.capture());
        order.verify(runs).start(started.capture());
        assertThat(saved.getValue()).returns(OffsetDateTime.parse("2030-01-01T03:20:00Z"), JobState::nextRunAt);
        assertThat(started.getValue()).isEqualTo(run)
                .returns("clean", JobRun::job)
                .returns(RunTrigger.SCHEDULE, JobRun::trigger)
                .returns(RunStatus.RUNNING, JobRun::status)
                .returns("janus-0", JobRun::instance)
                .returns(null, JobRun::startedBy)
                .returns(clock.now(), JobRun::startedAt)
                .returns(clock.now(), JobRun::lastSeenAt);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("notes when a job only runs again because it failed")
    void retry() {
        JobState failed = state("clean", clock.now()).toBuilder().failures(1).build();
        when(jobs.findDueForUpdate(any(), any())).thenReturn(Optional.of(failed));
        when(runs.start(any())).thenReturn(true);

        assertThat(starter.startNext()).get().returns(RunTrigger.RETRY, JobRun::trigger);

        verify(jobs).save(saved.capture());
        assertThat(saved.getValue().failures()).as("until it works").isEqualTo(1);
    }

    @Test
    @DisplayName("has nothing to do when no job is due")
    void nothingDue() {
        when(jobs.findDueForUpdate(any(), any())).thenReturn(Optional.empty());

        assertThat(starter.startNext()).isEmpty();

        verifyNoInteractions(runs);
    }

    @Test
    @DisplayName("starts a job because an operator wants it, and leaves the schedule alone")
    void now() {
        Caller operator = Caller.builder().type(Caller.Type.SESSION).userId(UUID.randomUUID()).build();
        when(provenance.get()).thenReturn(new Provenance(operator, null, null));
        when(runs.start(any())).thenReturn(true);

        JobRun run = starter.startNow("clean").getData();

        assertThat(run)
                .returns(RunTrigger.OPERATOR, JobRun::trigger)
                .returns(new Actor(Actor.Type.USER, operator.userId(), null), JobRun::startedBy);
        verify(events).fire(requested.capture());
        assertThat(requested.getValue()).isEqualTo(new JobRequested("clean", run.id()));
        verifyNoInteractions(jobs);
    }

    @Test
    @DisplayName("does not start a job that runs already")
    void running() {
        when(provenance.get()).thenReturn(new Provenance(null, null, null));
        when(runs.start(any())).thenReturn(false);

        assertThat(starter.startNow("clean"))
                .returns(409, Result::getStatus).returns("The job is running", Result::getError);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("does not know every job")
    void unknown() {
        assertThat(starter.startNow("cook")).returns(404, Result::getStatus);
    }
}
