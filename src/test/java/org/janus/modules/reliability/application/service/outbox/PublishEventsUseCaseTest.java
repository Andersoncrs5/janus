package org.janus.modules.reliability.application.service.outbox;

import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PublishEventsUseCase")
class PublishEventsUseCaseTest {

    private static final int BATCH = 100;

    @Mock
    AdvisoryLock lock;

    @Mock
    OutboxRepository repository;

    @Mock
    EventPublisher publisher;

    @Mock
    DeliveryMetrics deliveries;

    @InjectMocks
    PublishEventsUseCase useCase;

    private List<OutboxEvent> waiting(int count) {
        List<OutboxEvent> events = IntStream.range(0, count)
                .mapToObj(n -> new OutboxEvent(UUID.randomUUID(), "door.opened", "door", "{}", OffsetDateTime.MIN, null))
                .toList();
        when(lock.tryAcquire("janus.outbox")).thenReturn(true);
        when(repository.findOldest(BATCH)).thenReturn(events);
        return events;
    }

    private static List<UUID> ids(List<OutboxEvent> events) {
        return events.stream().map(OutboxEvent::id).toList();
    }

    @ParameterizedTest
    @CsvSource({"3, ALL", "100, SOME"})
    @DisplayName("publishes the events and only then deletes them, and says whether others may be waiting")
    void publishes(int waiting, Published expected) {
        List<OutboxEvent> events = waiting(waiting);
        when(publisher.publish(events)).thenReturn(waiting);

        assertThat(useCase.execute()).isEqualTo(expected);

        InOrder order = inOrder(lock, repository, publisher, deliveries);
        order.verify(lock).tryAcquire("janus.outbox");
        order.verify(repository).findOldest(BATCH);
        order.verify(publisher).publish(events);
        order.verify(repository).delete(ids(events));
        order.verify(deliveries).count("events", Outcome.DELIVERED, waiting);
    }

    @Test
    @DisplayName("keeps the events from the first one that the broker did not take")
    void keepsTheOthers() {
        List<OutboxEvent> events = waiting(3);
        when(publisher.publish(events)).thenReturn(2);

        assertThat(useCase.execute()).isEqualTo(Published.STUCK);

        verify(repository).delete(ids(events.subList(0, 2)));
        verify(deliveries).count("events", Outcome.DELIVERED, 2);
        verify(deliveries).count("events", Outcome.POSTPONED);
    }

    @Test
    @DisplayName("deletes nothing when the broker does not answer")
    void unavailable() {
        when(publisher.publish(waiting(3))).thenReturn(0);

        assertThat(useCase.execute()).isEqualTo(Published.STUCK);

        verify(repository, never()).delete(any());
    }

    @Test
    @DisplayName("does not talk to the broker when there is nothing to tell")
    void nothing() {
        waiting(0);

        assertThat(useCase.execute()).isEqualTo(Published.ALL);

        verifyNoInteractions(publisher, deliveries);
        verify(repository, never()).delete(any());
    }

    @Test
    @DisplayName("leaves the work to the instance that is already doing it, which keeps the order")
    void oneAtATime() {
        when(lock.tryAcquire("janus.outbox")).thenReturn(false);

        assertThat(useCase.execute()).isEqualTo(Published.ALL);

        verifyNoInteractions(repository, publisher);
    }
}
