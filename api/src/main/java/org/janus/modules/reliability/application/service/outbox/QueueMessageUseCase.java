package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutgoingMessage;
import org.janus.modules.reliability.port.in.outbox.IQueueMessageUseCase;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class QueueMessageUseCase implements IQueueMessageUseCase {

    private final OutboxRepository repository;
    private final SealedMessages sealed;
    private final Clock clock;

    @Override
    public void execute(OutgoingMessage message) {
        UUID id = UUID.randomUUID();
        repository.insert(new OutboxEvent(id, message.topic(), message.type(), message.subject(),
                sealed.seal(id, message.content()), OffsetDateTime.now(clock), RequestTrace.current()));
    }
}
