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
    public Published execute() {
        if (!lock.tryAcquire(LOCK)) {
            return Published.ALL;
        }
        List<OutboxEvent> events = repository.findOldest(BATCH);
        if (events.isEmpty()) {
            return Published.ALL;
        }

        int published = publisher.publish(events);
        if (published > 0) {
            // By id: an older event may only show up now, when its transaction ends
            repository.delete(events.stream().limit(published).map(OutboxEvent::id).toList());
            deliveries.count(QUEUE, Outcome.DELIVERED, published);
        }
        if (published < events.size()) {
            deliveries.count(QUEUE, Outcome.POSTPONED);
            return Published.STUCK;
        }
        return published == BATCH ? Published.SOME : Published.ALL;
    }
}
