package org.janus.modules.activity.application.dto.request;

import jakarta.annotation.Nullable;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;

import java.time.OffsetDateTime;
import java.util.UUID;

public record RequestRecordDTO(
        long id,
        OffsetDateTime occurredAt,
        String method,
        String route,
        String path,
        int status,
        int durationMillis,
        Actor.Type actorType,
        UUID actorId,
        UUID credentialId,
        @Nullable UUID actingAs,
        String ipAddress,
        String userAgent,
        String traceId
) {

    public static RequestRecordDTO of(RequestRecord request) {
        ClientInfo client = request.client();
        return new RequestRecordDTO(
                request.id(),
                request.occurredAt(),
                request.method(),
                request.route(),
                request.path(),
                request.status(),
                request.millis(),
                request.actor().type(),
                request.actor().id(),
                request.actor().credentialId(),
                request.actor().actingAs(),
                client == null ? null : client.ipAddress(),
                client == null ? null : client.userAgent(),
                request.traceId());
    }
}
