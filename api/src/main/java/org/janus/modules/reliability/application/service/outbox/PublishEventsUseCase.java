package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.modules.reliability.port.out.EventPublisher.Answer;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@ApplicationScoped
@RequiredArgsConstructor
public class PublishEventsUseCase implements IPublishEventsUseCase {

    private static final String LOCK = "janus.outbox";
    private static final int BATCH = 100;

    private final AdvisoryLock lock;
    private final OutboxRepository repository;
    private final EventPublisher publisher;
    private final SealedMessages sealed;
    private final DeadLetters deadLetters;
    private final DeliveryMetrics deliveries;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Published execute(Set<String> pausedTopics) {
        if (!lock.tryAcquire(LOCK)) {
            return Published.NOTHING;
        }
        List<OutboxEvent> events = repository.findOldest(BATCH, pausedTopics);
        if (events.isEmpty()) {
            return Published.NOTHING;
        }

        Map<UUID, String> refused = new HashMap<>();
        Answer answer = publisher.publish(open(events, refused));
        answer.refused().forEach((event, reason) -> refused.put(event.id(), reason));
        OffsetDateTime now = OffsetDateTime.now(clock);
        events.stream()
                .filter(event -> refused.containsKey(event.id()))
                .forEach(event -> deadLetters.keep(EventLetters.of(event, refused.get(event.id()), now)));

        // By id: an older event may only show up now, when its transaction ends
        Set<UUID> taken = answer.taken().stream().map(OutboxEvent::id).collect(Collectors.toSet());
        settle(events, taken, OutboxStatus.SENT, now);
        settle(events, refused.keySet(), OutboxStatus.REFUSED, now);
        count(Outcome.DELIVERED, answer.taken().size());
        count(Outcome.REFUSED, refused.size());

        Set<String> stuckTopics = events.stream()
                .filter(event -> !taken.contains(event.id()) && !refused.containsKey(event.id()))
                .map(OutboxEvent::topic)
                .collect(Collectors.toSet());
        if (!stuckTopics.isEmpty()) {
            deliveries.count(EventLetters.QUEUE, Outcome.POSTPONED);
        }
        return new Published(events.size() == BATCH, stuckTopics);
    }

    private void settle(List<OutboxEvent> events, Set<UUID> settled, OutboxStatus status, OffsetDateTime now) {
        List<UUID> ids = events.stream().map(OutboxEvent::id).filter(settled::contains).toList();
        if (!ids.isEmpty()) {
            repository.settle(ids, status, now);
        }
    }

    /**
     * @param refused gets the ones that nobody can read anymore, and why
     */
    private List<OutboxEvent> open(List<OutboxEvent> events, Map<UUID, String> refused) {
        List<OutboxEvent> open = new ArrayList<>();
        for (OutboxEvent event : events) {
            try {
                open.add(sealed.open(event));
            } catch (IllegalStateException e) {
                refused.put(event.id(), e.getMessage());
            }
        }
        return open;
    }

    private void count(Outcome outcome, int howMany) {
        if (howMany > 0) {
            deliveries.count(EventLetters.QUEUE, outcome, howMany);
        }
    }
}
