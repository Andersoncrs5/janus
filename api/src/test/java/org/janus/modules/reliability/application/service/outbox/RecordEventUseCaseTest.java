package org.janus.modules.reliability.application.service.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.context.Scope;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.InternalEvent;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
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
    private static final Provenance BY_ANA = new Provenance(
            Caller.builder().type(Caller.Type.SESSION)
                    .userId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build(),
            new ClientInfo("203.0.113.9", "Firefox"), null);

    private static final StateSource.Ids NONE = (_, _) -> List.of();

    private record Door(String colour) {
    }

    @Mock
    OutboxRepository repository;

    @Captor
    ArgumentCaptor<OutboxEvent> stored;

    TestClock clock = new TestClock();

    private RecordEventUseCase useCase(boolean enabled, boolean doors, StateSource... sources) {
        EventProperties properties = ConfigMappings.of(EventProperties.class, Map.of(
                "janus.events.enabled", String.valueOf(enabled),
                "janus.events.topics.door.enabled", String.valueOf(doors),
                "janus.events.topics.door.name", "house.doors"));
        return new RecordEventUseCase(
                properties, repository, List.of(sources), new JsonCodec(new ObjectMapper()), clock);
    }

    @Test
    @DisplayName("keeps what happened, when, and in which request")
    void keeps() {
        try (Scope ignored = Span.wrap(REQUEST).makeCurrent()) {
            useCase(true, true).execute(EVENT, BY_ANA);
        }

        verify(repository).insert(stored.capture());
        String ana = BY_ANA.caller().userId().toString();
        assertThat(stored.getValue())
                .returns("house.doors", OutboxEvent::topic)
                .returns("door.opened", OutboxEvent::type)
                .returns(EVENT.doorId().toString(), OutboxEvent::subject)
                .returns("{\"doorId\":\"" + EVENT.doorId() + "\",\"times\":3,"
                        + "\"actor\":{\"type\":\"USER\",\"id\":\"" + ana + "\"}}", OutboxEvent::data)
                .returns(clock.now(), OutboxEvent::occurredAt)
                .returns("00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01", OutboxEvent::traceparent);
    }

    static Stream<Arguments> states() {
        return Stream.of(
                argumentSet("how it is now", Optional.of(new Door("blue")), "{\"colour\":\"blue\"}"),
                argumentSet("nothing when it is gone", Optional.empty(), "null"));
    }

    @ParameterizedTest
    @MethodSource("states")
    @DisplayName("says about what the event is about")
    void state(Optional<?> state, String expected) {
        StateSource windows = new StateSource("window", _ -> Optional.of(new Door("green")), NONE);
        StateSource doors = new StateSource("door", id -> id.equals(EVENT.subject()) ? state : Optional.empty(), NONE);

        useCase(true, true, windows, doors).execute(EVENT, BY_ANA);

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue().data()).endsWith(",\"state\":" + expected + "}");
    }

    @Test
    @DisplayName("gives each event an id of its own, which lets the others notice a repeated one")
    void identifies() {
        RecordEventUseCase useCase = useCase(true, true);

        useCase.execute(EVENT, BY_ANA);
        useCase.execute(EVENT, BY_ANA);

        verify(repository, times(2)).insert(stored.capture());
        assertThat(stored.getAllValues()).extracting(OutboxEvent::id).doesNotContainNull().doesNotHaveDuplicates();
        assertThat(stored.getValue().traceparent()).as("there was no request").isNull();
    }

    @Test
    @DisplayName("keeps nothing about what only concerns Janus itself")
    void internal() {
        useCase(true, true).execute(new InternalEvent() {
            @Override
            public String type() {
                return "door.painted";
            }

            @Override
            public String subject() {
                return "door";
            }
        }, BY_ANA);

        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @CsvSource({"false, true", "true, false", "false, false"})
    @DisplayName("keeps nothing when nobody is going to publish it: neither the events at all, nor the ones like this")
    void turnedOff(boolean enabled, boolean doors) {
        useCase(enabled, doors).execute(EVENT, BY_ANA);

        verifyNoInteractions(repository);
    }
}
