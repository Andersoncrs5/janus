package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.modules.reliability.port.out.EventPublisher;
import org.janus.modules.reliability.port.out.EventPublisher.Answer;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@ApplicationScoped
@RequiredArgsConstructor
public class PublishEventsUseCase implements IPublishEventsUseCase {

    private static final String LOCK = "janus.outbox";
    private static final int BATCH = 100;

    private final AdvisoryLock lock;
    private final OutboxRepository repository;
    private final EventPublisher publisher;
    private final DeadLetters deadLetters;
    private final DeliveryMetrics deliveries;
    private final Clock clock;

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

        Answer answer = publisher.publish(events);
        OffsetDateTime now = OffsetDateTime.now(clock);
        answer.refused().forEach((event, reason) -> deadLetters.keep(EventLetters.of(event, reason, now)));

        Set<OutboxEvent> done = new HashSet<>(answer.taken());
        done.addAll(answer.refused().keySet());
        if (!done.isEmpty()) {
            // By id: an older event may only show up now, when its transaction ends
            repository.delete(events.stream().filter(done::contains).map(OutboxEvent::id).toList());
        }
        count(Outcome.DELIVERED, answer.taken().size());
        count(Outcome.REFUSED, answer.refused().size());

        Set<String> stuckTopics = events.stream()
                .filter(event -> !done.contains(event))
                .map(OutboxEvent::topic)
                .collect(Collectors.toSet());
        if (!stuckTopics.isEmpty()) {
            deliveries.count(EventLetters.QUEUE, Outcome.POSTPONED);
        }
        return new Published(events.size() == BATCH, stuckTopics);
    }

    private void count(Outcome outcome, int howMany) {
        if (howMany > 0) {
            deliveries.count(EventLetters.QUEUE, outcome, howMany);
        }
    }
}
