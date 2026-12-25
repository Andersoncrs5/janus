package org.janus.modules.audit.application.dto.record;

import com.fasterxml.jackson.annotation.JsonRawValue;
import jakarta.annotation.Nullable;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * @param summary says the rest in a sentence
 */
public record AuditRecordDTO(
        long id,
        OffsetDateTime occurredAt,
        String event,
        Outcome outcome,
        String summary,
        Actor.Type actorType,
        UUID actorId,
        UUID credentialId,
        @Nullable UUID actingAs,
        String subject,
        String ipAddress,
        String userAgent,
        String traceId,
        @JsonRawValue
        @Schema(type = SchemaType.OBJECT, additionalProperties = Schema.True.class)
        String data
) {

    public static AuditRecordDTO of(AuditRecord record, String summary) {
        ClientInfo client = record.client();
        return new AuditRecordDTO(
                record.id(),
                record.occurredAt(),
                record.event(),
                record.outcome(),
                summary,
                record.actor().type(),
                record.actor().id(),
                record.actor().credentialId(),
                record.actor().actingAs(),
                record.subject(),
                client == null ? null : client.ipAddress(),
                client == null ? null : client.userAgent(),
                record.traceId(),
                record.data());
    }
}
