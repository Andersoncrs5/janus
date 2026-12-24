package org.janus.modules.audit.application.dto.record;

import com.fasterxml.jackson.annotation.JsonRawValue;
import org.janus.modules.audit.domain.record.Actor;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.shared.domain.client.ClientInfo;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AuditRecordDTO(
        long id,
        OffsetDateTime occurredAt,
        String event,
        Outcome outcome,
        Actor.Type actorType,
        UUID actorId,
        UUID credentialId,
        String subject,
        String ipAddress,
        String userAgent,
        String traceId,
        @JsonRawValue String data
) {

    public static AuditRecordDTO of(AuditRecord record) {
        ClientInfo client = record.client();
        return new AuditRecordDTO(
                record.id(),
                record.occurredAt(),
                record.event(),
                record.outcome(),
                record.actor().type(),
                record.actor().id(),
                record.actor().credentialId(),
                record.subject(),
                client == null ? null : client.ipAddress(),
                client == null ? null : client.userAgent(),
                record.traceId(),
                record.data());
    }
}
