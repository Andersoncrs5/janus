package org.janus.modules.reliability.application.dto.outbox;

import org.janus.modules.reliability.domain.outbox.OutboxEntry;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * @param subject   whom or what it is about
 * @param settledAt when it was sent or refused
 * @param traceId   finds the request that caused it in the logs and in the traces
 * @param data      only when one event is asked for, and it has no secrets
 */
public record OutboxEventDTO(
        UUID id,
        String topic,
        String type,
        String subject,
        OutboxStatus status,
        OffsetDateTime occurredAt,
        OffsetDateTime settledAt,
        String traceId,
        Map<String, Object> data
) {

    public static OutboxEventDTO of(OutboxEntry entry, @Nullable Map<String, Object> data) {
        OutboxEvent event = entry.event();
        return new OutboxEventDTO(event.id(), event.topic(), event.type(), event.subject(), entry.status(),
                event.occurredAt(), entry.settledAt(), RequestTrace.idOf(event.traceparent()), data);
    }
}
