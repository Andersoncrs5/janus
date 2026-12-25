package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetterQueue;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.shared.infrastructure.properties.NotifyProperties;

import java.time.OffsetDateTime;

/**
 * Puts events that Kafka did not want in the outbox again. They keep their id, so whoever got them after all knows
 * them.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class EventLetters implements DeadLetterQueue {

    static final String QUEUE = "events";

    private final EventProperties events;
    private final NotifyProperties notifications;
    private final OutboxRepository repository;

    static DeadLetter of(OutboxEvent event, String reason, OffsetDateTime now) {
        return new DeadLetter(event.id(), QUEUE, event.type(), event.subject(), event.data(), reason,
                event.occurredAt(), now, event.traceparent());
    }

    @Override
    public String name() {
        return QUEUE;
    }

    @Override
    public Result<Void> resend(DeadLetter letter, Caller operator) {
        return events.topicOf(letter.type()).or(() -> notifications.topicOf(letter.type())).map(topic -> {
            repository.insertAgain(new OutboxEvent(letter.id(), topic, letter.type(), letter.subject(), letter.payload(),
                    letter.createdAt(), letter.traceparent()));
            return Result.<Void>ok();
        }).orElseGet(() -> Result.conflict("The messages of this kind are turned off"));
    }
}
