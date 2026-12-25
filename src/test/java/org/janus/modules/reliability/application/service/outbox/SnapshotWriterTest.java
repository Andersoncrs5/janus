package org.janus.modules.reliability.application.service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nullable;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SnapshotWriter")
class SnapshotWriterTest {

    private static final UUID FRONT = UUID.randomUUID();
    private static final UUID BACK = UUID.randomUUID();

    private record Door(String colour) {
    }

    @Mock
    OutboxRepository repository;

    @Captor
    ArgumentCaptor<OutboxEvent> stored;

    TestClock clock = new TestClock();

    private StateSource doors(@Nullable UUID last, UUID... ids) {
        Map<String, Door> doors = Map.of(FRONT.toString(), new Door("blue"));
        return new StateSource("door", id -> Optional.ofNullable(doors.get(id)), (after, limit) ->
                Objects.equals(after, last) && limit == 500 ? List.of(ids) : List.of());
    }

    @Test
    @DisplayName("tells how things are, as an event that says nothing else")
    void writes() {
        SnapshotWriter writer = new SnapshotWriter(repository, new JsonCodec(new ObjectMapper()), clock);

        SnapshotWriter.Part part = writer.write(doors(null, FRONT, BACK), "house.doors", null);

        assertThat(part).isEqualTo(new SnapshotWriter.Part(1, BACK));
        verify(repository).insert(stored.capture());
        assertThat(stored.getValue())
                .returns("house.doors", OutboxEvent::topic)
                .returns("door.snapshot", OutboxEvent::type)
                .returns(FRONT.toString(), OutboxEvent::subject)
                .returns("{\"actor\":{\"type\":\"SYSTEM\",\"id\":null},\"state\":{\"colour\":\"blue\"}}",
                        OutboxEvent::data)
                .returns(null, OutboxEvent::traceparent);
        assertThat(stored.getValue().occurredAt())
                .as("a change that happens at the same moment must win")
                .isEqualTo(clock.now().minusMinutes(1));
    }

    @Test
    @DisplayName("says where to go on, and that there is nothing left")
    void parts() {
        SnapshotWriter writer = new SnapshotWriter(repository, new JsonCodec(new ObjectMapper()), clock);

        assertThat(writer.write(doors(FRONT, BACK), "house.doors", FRONT).last()).isEqualTo(BACK);
        assertThat(writer.write(doors(null, FRONT), "house.doors", BACK)).isEqualTo(new SnapshotWriter.Part(0, null));
    }
}
