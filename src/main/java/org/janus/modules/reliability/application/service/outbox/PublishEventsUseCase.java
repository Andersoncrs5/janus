package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@ApplicationScoped
@RequiredArgsConstructor
public class PublishEventsUseCase implements IPublishEventsUseCase {

    private static final String LOCK = "janus.outbox";
    private static final String QUEUE = "events";
    private static final int BATCH = 100;

    private final AdvisoryLock lock;
    private final OutboxRepository repository;
    private final EventPublisher publisher;
    private final DeliveryMetrics deliveries;

    @Override
    @Transactional
    public Published execute(Set<String> pausedTopics) {
        if (!lock.tryAcquire(LOCK)) {
            return Published.NOTHING;
        }
        List<OutboxEvent> events = repository.findOldest(BATCH, pausedTopics);
        if (events.isEmpty()) {
            return Published.NOTHING;
        }

        List<OutboxEvent> taken = publisher.publish(events);
        if (!taken.isEmpty()) {
            // By id: an older event may only show up now, when its transaction ends
            repository.delete(taken.stream().map(OutboxEvent::id).toList());
            deliveries.count(QUEUE, Outcome.DELIVERED, taken.size());
        }
        Set<String> stuckTopics = events.stream()
                .filter(event -> !taken.contains(event))
                .map(OutboxEvent::topic)
                .collect(Collectors.toSet());
        if (!stuckTopics.isEmpty()) {
            deliveries.count(QUEUE, Outcome.POSTPONED);
        }
        return new Published(events.size() == BATCH, stuckTopics);
    }
}
