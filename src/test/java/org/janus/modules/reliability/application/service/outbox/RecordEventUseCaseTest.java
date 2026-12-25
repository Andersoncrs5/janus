package org.janus.modules.reliability.application.service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.context.Scope;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@DisplayName("RecordEventUseCase")
class RecordEventUseCaseTest {

    private static final SpanContext REQUEST = SpanContext.create("0af7651916cd43dd8448eb211c80319c",
            "b7ad6b7169203331", TraceFlags.getSampled(), TraceState.getDefault());

    private record DoorOpened(UUID doorId, int times) implements DomainEvent {

        @Override
        public String type() {
            return "door.opened";
        }

        @Override
        public String subject() {
            return doorId.toString();
        }
    }

    private static final DoorOpened EVENT = new DoorOpened(UUID.randomUUID(), 3);

    @Mock
    OutboxRepository repository;

    @Captor
    ArgumentCaptor<OutboxEvent> stored;

    TestClock clock = new TestClock();

    private RecordEventUseCase useCase(boolean enabled, boolean doors) {
        EventProperties properties = ConfigMappings.of(EventProperties.class, Map.of(
                "janus.events.enabled", String.valueOf(enabled),
                "janus.events.topics.door.enabled", String.valueOf(doors),
                "janus.events.topics.door.name", "house.doors"));
        return new RecordEventUseCase(properties, repository, new JsonCodec(new ObjectMapper()), clock);
    }

    @Test
    @DisplayName("keeps what happened, when, and in which request")
    void keeps() {
        try (Scope ignored = Span.wrap(REQUEST).makeCurrent()) {
            useCase(true, true).execute(EVENT);
        }

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue())
                .returns("house.doors", OutboxEvent::topic)
                .returns("door.opened", OutboxEvent::type)
                .returns(EVENT.doorId().toString(), OutboxEvent::subject)
                .returns("{\"doorId\":\"" + EVENT.doorId() + "\",\"times\":3}", OutboxEvent::data)
                .returns(clock.now(), OutboxEvent::occurredAt)
                .returns("00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01", OutboxEvent::traceparent);
    }

    @Test
    @DisplayName("gives each event an id of its own, which lets the others notice a repeated one")
    void identifies() {
        RecordEventUseCase useCase = useCase(true, true);

        useCase.execute(EVENT);
        useCase.execute(EVENT);

        verify(repository, times(2)).insert(stored.capture());
        assertThat(stored.getAllValues()).extracting(OutboxEvent::id).doesNotContainNull().doesNotHaveDuplicates();
        assertThat(stored.getValue().traceparent()).as("there was no request").isNull();
    }

    @ParameterizedTest
    @CsvSource({"false, true", "true, false", "false, false"})
    @DisplayName("keeps nothing when nobody is going to publish it: neither the events at all, nor the ones like this")
    void turnedOff(boolean enabled, boolean doors) {
        useCase(enabled, doors).execute(EVENT);

        verifyNoInteractions(repository);
    }
}
