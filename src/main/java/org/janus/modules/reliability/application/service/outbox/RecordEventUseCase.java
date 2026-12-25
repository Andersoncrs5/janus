package org.janus.modules.reliability.application.service.outbox;

import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.quarkus.arc.All;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.in.outbox.IRecordEventUseCase;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.InternalEvent;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.EventProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class RecordEventUseCase implements IRecordEventUseCase {

    private static final String TRACEPARENT = "traceparent";

    private final EventProperties properties;
    private final OutboxRepository repository;
    private final Map<String, StateSource> states;
    private final JsonCodec json;
    private final Clock clock;

    @Inject
    public RecordEventUseCase(
            EventProperties properties,
            OutboxRepository repository,
            @All List<StateSource> states,
            JsonCodec json,
            Clock clock
    ) {
        this.properties = properties;
        this.repository = repository;
        this.states = states.stream().collect(Collectors.toMap(StateSource::kind, Function.identity()));
        this.json = json;
        this.clock = clock;
    }

    /**
     * Who made the event happen. How they proved who they are stays in the audit log.
     */
    private record Author(Actor.Type type, @Nullable UUID id) {
    }

    @Override
    @Transactional(Transactional.TxType.MANDATORY)
    public void execute(DomainEvent event, Provenance provenance) {
        if (event instanceof InternalEvent) {
            return;
        }
        properties.topicOf(event.type()).ifPresent(topic -> repository.insert(new OutboxEvent(
                UUID.randomUUID(), topic, event.type(), event.subject(), describe(event, Actor.of(provenance)),
                OffsetDateTime.now(clock), traceparent())));
    }

    private String describe(DomainEvent event, Actor actor) {
        Map<String, Object> more = new LinkedHashMap<>();
        more.put("actor", new Author(actor.type(), actor.id()));
        StateSource source = states.get(event.type().substring(0, event.type().indexOf('.')));
        if (source != null) {
            more.put("state", source.find(event.subject()).orElse(null));
        }
        return json.write(event, more);
    }

    private static @Nullable String traceparent() {
        Map<String, String> carrier = new HashMap<>();
        W3CTraceContextPropagator.getInstance().inject(Context.current(), carrier, Map::put);
        return carrier.get(TRACEPARENT);
    }
}
