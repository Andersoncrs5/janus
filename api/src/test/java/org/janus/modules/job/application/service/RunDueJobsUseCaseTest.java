package org.janus.modules.job.application.service;

import org.janus.modules.job.JobSamples;
import org.janus.modules.job.domain.JobRun;
import org.janus.shared.infrastructure.background.Background;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RunDueJobsUseCase")
class RunDueJobsUseCaseTest {

    @Mock
    JobStarter starter;

    @Mock
    JobRunner runner;

    @Mock
    JobArchive archive;

    @Mock
    Background background;

    @InjectMocks
    RunDueJobsUseCase useCase;

    @Test
    @DisplayName("starts all jobs that are due, none of which waits for another one")
    void starts() {
        JobRun clean = JobSamples.run("clean", OffsetDateTime.now());
        JobRun cook = JobSamples.run("cook", OffsetDateTime.now());
        when(starter.startNext()).thenReturn(Optional.of(clean), Optional.of(cook), Optional.empty());
        List<Runnable> work = new ArrayList<>();
        doAnswer(call -> work.add(call.getArgument(0))).when(background).run(any());

        useCase.execute();

        InOrder order = inOrder(runner, archive, starter);
        order.verify(runner).showSignOfLife();
        order.verify(archive).loseTheOnesOfTheGone();
        order.verify(starter, times(3)).startNext();
        verify(runner, never()).run(any());

        work.forEach(Runnable::run);
        verify(runner).run(clean);
        verify(runner).run(cook);
    }
}
