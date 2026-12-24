package org.janus.modules.reliability.adapter.in.schedule;

import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Map;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Job that publishes the events")
class OutboxJobsTest {

    @Mock
    IPublishEventsUseCase publishEvents;

    TestClock clock = new TestClock();

    private OutboxJobs jobs(boolean enabled) {
        return new OutboxJobs(ConfigMappings.of(EventProperties.class,
                Map.of("janus.events.enabled", String.valueOf(enabled))), publishEvents, clock);
    }

    @Test
    @DisplayName("goes on until nothing waits")
    void untilNothingWaits() {
        when(publishEvents.execute()).thenReturn(Published.SOME, Published.SOME, Published.ALL);

        jobs(true).publish();

        verify(publishEvents, times(3)).execute();
    }

    @Test
    @DisplayName("gives a broker with problems half a minute")
    void waitsForTheBroker() {
        when(publishEvents.execute()).thenReturn(Published.STUCK, Published.ALL);
        OutboxJobs jobs = jobs(true);

        jobs.publish();
        clock.advance(Duration.ofSeconds(29));
        jobs.publish();
        verify(publishEvents, times(1)).execute();

        clock.advance(Duration.ofSeconds(1));
        jobs.publish();
        verify(publishEvents, times(2)).execute();
    }

    @Test
    @DisplayName("does nothing where nobody wants the events")
    void turnedOff() {
        jobs(false).publish();

        verifyNoInteractions(publishEvents);
    }
}
