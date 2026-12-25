package org.janus.modules.job.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.job.JobSamples;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.event.JobFailed;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("JobArchive")
class JobArchiveTest {

    @Mock
    JobRunRepository runs;

    @Mock
    Event<DomainEvent> events;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    JobArchive archive;

    @Test
    @DisplayName("keeps what a job did")
    void keeps() {
        JobRun run = JobSamples.run("clean", clock.now()).toBuilder().status(RunStatus.SUCCEEDED).build();

        archive.finish(run);

        verify(runs).finish(run);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("says that a job failed")
    void failed() {
        JobRun run = JobSamples.run("clean", clock.now()).toBuilder().status(RunStatus.FAILED).report("why").build();

        archive.finish(run);

        verify(events).fire(new JobFailed("clean", run.id(), "why"));
    }

    @Test
    @DisplayName("gives up the runs of an instance that is gone")
    void lost() {
        JobRun run = JobSamples.run("clean", clock.now().minusHours(1));
        when(runs.lose(clock.now().minusMinutes(2), clock.now(), "The instance that ran it is gone"))
                .thenReturn(List.of(run));

        archive.loseTheOnesOfTheGone();

        verify(events).fire(new JobFailed("clean", run.id(), "The instance that ran it is gone"));
    }
}
