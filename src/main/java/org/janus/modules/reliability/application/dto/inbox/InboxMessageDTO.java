package org.janus.modules.reliability.application.dto.inbox;

import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * @param senderId the application, by its {@code id} at {@code /v1/oauth-client}
 * @param traceId  finds it in the logs and in the traces
 */
public record InboxMessageDTO(
        UUID id,
        UUID senderId,
        String messageId,
        String source,
        String type,
        InboxStatus status,
        UUID resultId,
        String code,
        String reason,
        OffsetDateTime receivedAt,
        int waits,
        OffsetDateTime nextAttemptAt,
        String traceId
) {

    public static InboxMessageDTO of(InboxMessage message) {
        return new InboxMessageDTO(message.id(), message.senderId(), message.messageId(), message.source(),
                message.type(), message.status(), message.resultId(), message.code(), message.reason(),
                message.receivedAt(), message.waits(), message.nextAttemptAt(), RequestTrace.idOf(message.traceparent()));
    }
}
