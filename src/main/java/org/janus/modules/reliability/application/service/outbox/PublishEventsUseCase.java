package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;

import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class PublishEventsUseCase implements IPublishEventsUseCase {

    private static final String LOCK = "janus.outbox";
    private static final int BATCH = 100;

    private final AdvisoryLock lock;
    private final OutboxRepository repository;
    private final EventPublisher publisher;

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
        }
        if (published < events.size()) {
            return Published.STUCK;
        }
        return published == BATCH ? Published.SOME : Published.ALL;
    }
}
