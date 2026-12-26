package org.janus.modules.reliability.application.service.outbox;

import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SendSnapshotUseCase")
class SendSnapshotUseCaseTest {

    private static final UUID LAST = UUID.randomUUID();
    private static final StateSource DOORS = source("door");
    private static final StateSource WINDOWS = source("window");
    private static final StateSource ROOFS = source("roof");

    @Mock
    SnapshotWriter writer;

    @Mock
    OutboxRepository repository;

    @Mock
    Pause pause;

    private static StateSource source(String kind) {
        return new StateSource(kind, _ -> Optional.empty(), (_, _) -> List.of());
    }

    private SendSnapshotUseCase useCase(boolean enabled) {
        EventProperties properties = ConfigMappings.of(EventProperties.class, Map.of(
                "janus.events.enabled", String.valueOf(enabled),
                "janus.events.topics.door.enabled", "true",
                "janus.events.topics.door.name", "house.doors",
                "janus.events.topics.roof.enabled", "true",
                "janus.events.topics.roof.name", "house.roofs",
                "janus.events.topics.window.enabled", "false",
                "janus.events.topics.window.name", "house.windows"));
        return new SendSnapshotUseCase(List.of(WINDOWS, ROOFS, DOORS), properties, writer, repository, pause);
    }

    @Test
    @DisplayName("tells everything of every kind that somebody wants, some at a time")
    void tells() {
        when(writer.write(DOORS, "house.doors", null)).thenReturn(new SnapshotWriter.Part(500, LAST));
        when(writer.write(DOORS, "house.doors", LAST)).thenReturn(new SnapshotWriter.Part(12, LAST),
                new SnapshotWriter.Part(0, null));
        when(writer.write(ROOFS, "house.roofs", null)).thenReturn(new SnapshotWriter.Part(0, null));

        Result<Map<String, Long>> told = useCase(true).execute();

        assertThat(told.getData()).containsExactly(entry("door", 512L), entry("roof", 0L));
        verify(writer, never()).write(eq(WINDOWS), any(), any());
        verifyNoInteractions(pause);
    }

    @Test
    @DisplayName("tells nobody while the events are off")
    void off() {
        assertThat(useCase(false).execute()).returns(409, Result::getStatus);

        verifyNoInteractions(writer);
    }

    @Test
    @DisplayName("lets Kafka take what waits already, so that new events do not wait for long")
    void waits() {
        when(writer.write(any(), any(), any())).thenReturn(new SnapshotWriter.Part(0, null));
        when(repository.count()).thenReturn(5_001L, 5_001L, 5_000L);

        useCase(true).execute();

        InOrder order = inOrder(repository, pause, writer);
        order.verify(repository).count();
        order.verify(pause).last(Duration.ofSeconds(1));
        order.verify(repository).count();
        order.verify(pause).last(Duration.ofSeconds(1));
        order.verify(repository).count();
        order.verify(writer).write(DOORS, "house.doors", null);
    }

    @Test
    @DisplayName("gives up when Kafka takes nothing")
    void kafkaIsOut() {
        when(repository.count()).thenReturn(5_001L);

        assertThat(useCase(true).execute())
                .returns(503, Result::getStatus)
                .returns("Kafka does not take the events", Result::getError);

        verify(pause, times(600)).last(Duration.ofSeconds(1));
        verifyNoInteractions(writer);
    }
}
