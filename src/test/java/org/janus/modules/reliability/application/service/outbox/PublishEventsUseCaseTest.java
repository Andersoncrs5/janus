package org.janus.modules.reliability.application.service.outbox;

import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.modules.reliability.port.out.EventPublisher.Answer;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.only;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("PublishEventsUseCase")
class PublishEventsUseCaseTest {

    private static final Instant NOW = Instant.parse("2030-01-01T10:00:00Z");
    private static final OffsetDateTime AT = OffsetDateTime.ofInstant(NOW, ZoneOffset.UTC);
    private static final int BATCH = 100;
    private static final Set<String> PAUSED = Set.of("janus.roof");

    @Mock
    AdvisoryLock lock;

    @Mock
    OutboxRepository repository;

    @Mock
    EventPublisher publisher;

    @Mock
    DeadLetters deadLetters;

    @Mock
    DeliveryMetrics deliveries;

    @Spy
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    SealedMessages sealed;

    @InjectMocks
    PublishEventsUseCase useCase;

    @Captor
    ArgumentCaptor<DeadLetter> letter;

    private static OutboxEvent event(String topic) {
        return new OutboxEvent(UUID.randomUUID(), topic, "door.opened", "door", "{}", OffsetDateTime.MIN, null);
    }

    private void waiting(List<OutboxEvent> events) {
        when(lock.tryAcquire("janus.outbox")).thenReturn(true);
        when(repository.findOldest(BATCH, PAUSED)).thenReturn(events);
        lenient().when(sealed.open(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static List<UUID> ids(OutboxEvent... events) {
        return Arrays.stream(events).map(OutboxEvent::id).toList();
    }

    @ParameterizedTest
    @CsvSource({"3, false", "100, true"})
    @DisplayName("publishes the events and only then notes that they went, and says whether others may be waiting")
    void publishes(int waiting, boolean more) {
        List<OutboxEvent> events = Stream.generate(() -> event("janus.door")).limit(waiting).toList();
        waiting(events);
        when(publisher.publish(events)).thenReturn(new Answer(events, Map.of()));

        assertThat(useCase.execute(PAUSED)).isEqualTo(new Published(more, Set.of()));

        InOrder order = inOrder(lock, repository, publisher, deliveries);
        order.verify(lock).tryAcquire("janus.outbox");
        order.verify(repository).findOldest(BATCH, PAUSED);
        order.verify(publisher).publish(events);
        order.verify(repository).settle(ids(events.toArray(OutboxEvent[]::new)), OutboxStatus.SENT, AT);
        order.verify(deliveries).count("events", Outcome.DELIVERED, waiting);
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("keeps the events that the broker did not take, and tells which topics have a problem")
    void keepsTheOthers() {
        OutboxEvent door = event("janus.door");
        OutboxEvent window = event("janus.window");
        OutboxEvent otherDoor = event("janus.door");
        waiting(List.of(door, window, otherDoor));
        when(publisher.publish(List.of(door, window, otherDoor)))
                .thenReturn(new Answer(List.of(door, otherDoor), Map.of()));

        assertThat(useCase.execute(PAUSED)).isEqualTo(new Published(false, Set.of("janus.window")));

        verify(repository).settle(ids(door, otherDoor), OutboxStatus.SENT, AT);
        verify(deliveries).count("events", Outcome.DELIVERED, 2);
        verify(deliveries).count("events", Outcome.POSTPONED);
    }

    @Test
    @DisplayName("gives up an event that the broker never takes, so that the ones after it can go")
    void givesUp() {
        OutboxEvent huge = event("janus.door");
        OutboxEvent door = event("janus.door");
        waiting(List.of(huge, door));
        when(publisher.publish(List.of(huge, door)))
                .thenReturn(new Answer(List.of(door), Map.of(huge, "It is too large")));

        assertThat(useCase.execute(PAUSED)).as("no topic has a problem")
                .isEqualTo(new Published(false, Set.of()));

        InOrder order = inOrder(deadLetters, repository);
        order.verify(deadLetters).keep(new DeadLetter(huge.id(), "events", "door.opened", "door", "{}",
                "It is too large", huge.occurredAt(), AT, null));
        order.verify(repository).settle(ids(door), OutboxStatus.SENT, AT);
        order.verify(repository).settle(ids(huge), OutboxStatus.REFUSED, AT);
        verify(deliveries).count("events", Outcome.DELIVERED, 1);
        verify(deliveries).count("events", Outcome.REFUSED, 1);
        verifyNoMoreInteractions(deliveries);
    }

    @Test
    @DisplayName("tells the broker what a message says, and keeps it encrypted when the broker does not want it")
    void opens() {
        OutboxEvent taken = event("janus.door");
        OutboxEvent huge = event("janus.door");
        waiting(List.of(taken, huge));
        OutboxEvent openTaken = taken.toBuilder().data("{\"code\":1}").build();
        OutboxEvent openHuge = huge.toBuilder().data("{\"code\":2}").build();
        when(sealed.open(taken)).thenReturn(openTaken);
        when(sealed.open(huge)).thenReturn(openHuge);
        when(publisher.publish(List.of(openTaken, openHuge)))
                .thenReturn(new Answer(List.of(openTaken), Map.of(openHuge, "It is too large")));

        useCase.execute(PAUSED);

        verify(repository).settle(ids(taken), OutboxStatus.SENT, AT);
        verify(repository).settle(ids(huge), OutboxStatus.REFUSED, AT);
        verify(deadLetters).keep(letter.capture());
        assertThat(letter.getValue()).returns(huge.id(), DeadLetter::id).returns("{}", DeadLetter::payload);
    }

    @Test
    @DisplayName("gives up a message that cannot be decrypted, so that the ones after it can go")
    void unreadable() {
        OutboxEvent broken = event("janus.door");
        OutboxEvent door = event("janus.door");
        waiting(List.of(broken, door));
        when(sealed.open(broken)).thenThrow(new IllegalStateException("The secret was changed"));
        when(publisher.publish(List.of(door))).thenReturn(new Answer(List.of(door), Map.of()));

        assertThat(useCase.execute(PAUSED)).isEqualTo(new Published(false, Set.of()));

        verify(deadLetters).keep(letter.capture());
        assertThat(letter.getValue())
                .returns(broken.id(), DeadLetter::id).returns("The secret was changed", DeadLetter::reason);
        verify(repository).settle(ids(door), OutboxStatus.SENT, AT);
        verify(repository).settle(ids(broken), OutboxStatus.REFUSED, AT);
        verify(deliveries).count("events", Outcome.REFUSED, 1);
    }

    @Test
    @DisplayName("lets everything wait when the broker does not answer")
    void unavailable() {
        OutboxEvent door = event("janus.door");
        waiting(List.of(door));
        when(publisher.publish(List.of(door))).thenReturn(new Answer(List.of(), Map.of()));

        assertThat(useCase.execute(PAUSED)).isEqualTo(new Published(false, Set.of("janus.door")));

        verify(repository, never()).settle(any(), any(), any());
        verify(deliveries, only()).count("events", Outcome.POSTPONED);
    }

    @Test
    @DisplayName("does not talk to the broker when there is nothing to tell")
    void nothing() {
        waiting(List.of());

        assertThat(useCase.execute(PAUSED)).isEqualTo(Published.NOTHING);

        verifyNoInteractions(publisher, deliveries);
        verify(repository, never()).settle(any(), any(), any());
    }

    @Test
    @DisplayName("leaves the work to the instance that is already doing it, which keeps the order")
    void oneAtATime() {
        when(lock.tryAcquire("janus.outbox")).thenReturn(false);

        assertThat(useCase.execute(PAUSED)).isEqualTo(Published.NOTHING);

        verifyNoInteractions(repository, publisher);
    }
}
