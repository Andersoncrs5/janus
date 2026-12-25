package org.janus.modules.reliability.application.service.outbox;

import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.in.outbox.IRecordEventUseCase;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.EventProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RecordEventUseCase implements IRecordEventUseCase {

    private static final String TRACEPARENT = "traceparent";

    private final EventProperties properties;
    private final OutboxRepository repository;
    private final JsonCodec json;
    private final Clock clock;

    @Override
    @Transactional(Transactional.TxType.MANDATORY)
    public void execute(DomainEvent event) {
        properties.topicOf(event.type()).ifPresent(topic -> repository.insert(new OutboxEvent(
                UUID.randomUUID(), topic, event.type(), event.subject(), json.write(event),
                OffsetDateTime.now(clock), traceparent())));
    }

    private static @Nullable String traceparent() {
        Map<String, String> carrier = new HashMap<>();
        W3CTraceContextPropagator.getInstance().inject(Context.current(), carrier, Map::put);
        return carrier.get(TRACEPARENT);
    }
}
