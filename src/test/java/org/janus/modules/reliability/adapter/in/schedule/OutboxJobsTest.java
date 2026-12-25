package org.janus.modules.reliability.adapter.in.schedule;

import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.shared.infrastructure.properties.NotifyProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Job that publishes the events")
class OutboxJobsTest {

    private static final Published MORE = new Published(true, Set.of());

    @Mock
    IPublishEventsUseCase publishEvents;

    TestClock clock = new TestClock();

    private OutboxJobs jobs(boolean events, boolean notifications) {
        return new OutboxJobs(
                ConfigMappings.of(EventProperties.class, Map.of("janus.events.enabled", String.valueOf(events))),
                ConfigMappings.of(NotifyProperties.class, Map.of("janus.notify.enabled", String.valueOf(notifications))),
                publishEvents, clock);
    }

    @ParameterizedTest
    @CsvSource({"true, true", "true, false", "false, true"})
    @DisplayName("goes on until nothing waits, for who listens to events or to notifications")
    void untilNothingWaits(boolean events, boolean notifications) {
        when(publishEvents.execute(Set.of())).thenReturn(MORE, MORE, Published.NOTHING);

        jobs(events, notifications).publish();

        verify(publishEvents, times(3)).execute(Set.of());
    }

    @Test
    @DisplayName("gives a topic with problems half a minute, and goes on with the others")
    void waitsForTheTopic() {
        when(publishEvents.execute(any())).thenReturn(Published.NOTHING);
        when(publishEvents.execute(Set.of())).thenReturn(new Published(true, Set.of("janus.user")));
        OutboxJobs jobs = jobs(true, false);

        jobs.publish();
        clock.advance(Duration.ofSeconds(29));
        jobs.publish();
        verify(publishEvents, times(1)).execute(Set.of());
        verify(publishEvents, times(2)).execute(Set.of("janus.user"));

        clock.advance(Duration.ofSeconds(1));
        jobs.publish();
        verify(publishEvents, times(2)).execute(Set.of());
    }

    @Test
    @DisplayName("does nothing where nobody listens")
    void turnedOff() {
        jobs(false, false).publish();

        verifyNoInteractions(publishEvents);
    }
}
