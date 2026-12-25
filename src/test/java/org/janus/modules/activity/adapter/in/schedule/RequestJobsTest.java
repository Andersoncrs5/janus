package org.janus.modules.activity.adapter.in.schedule;

import io.quarkus.runtime.ShutdownEvent;
import org.janus.modules.activity.port.in.request.ISaveRequestsUseCase;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Jobs of the log of the requests")
class RequestJobsTest {

    private static final UnavailableException OUT = new UnavailableException("The database does not answer", null);

    @Mock
    ISaveRequestsUseCase saveRequests;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    RequestJobs jobs;

    @Test
    @DisplayName("save the requests, and leave the database alone for a while when it is out")
    void pause() {
        doThrow(OUT).doNothing().when(saveRequests).execute();

        jobs.save();
        clock.advance(Duration.ofSeconds(9));
        jobs.save();
        verify(saveRequests, times(1)).execute();

        clock.advance(Duration.ofSeconds(1));
        jobs.save();
        jobs.save();
        verify(saveRequests, times(3)).execute();
    }

    @Test
    @DisplayName("save the last ones before Janus stops, which nothing may prevent")
    void stop() {
        doThrow(OUT).when(saveRequests).execute();

        assertThatNoException().isThrownBy(() -> jobs.stop(new ShutdownEvent()));

        verify(saveRequests).execute();
    }
}
