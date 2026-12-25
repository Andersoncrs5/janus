package org.janus.modules.audit.application.dto.record;

import com.fasterxml.jackson.annotation.JsonRawValue;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A record as the user that it involves may see it. It does not say which operator did it, nor from where.
 */
public record OwnActivityDTO(
        long id,
        OffsetDateTime occurredAt,
        String event,
        Outcome outcome,
        By by,
        String ipAddress,
        String userAgent,
        @JsonRawValue
        @Schema(type = SchemaType.OBJECT, additionalProperties = Schema.True.class)
        String data
) {

    public enum By {
        YOU,
        /** A program with a key of yours. */
        YOUR_KEY,
        /** Somebody who administers the users. */
        OPERATOR,
        /** An application, for itself or for somebody. */
        APPLICATION,
        /** Janus itself. */
        SYSTEM,
        /** Nobody had logged in, as in a login. */
        UNKNOWN
    }

    public static OwnActivityDTO of(AuditRecord record, UUID userId) {
        By by = by(record.actor(), userId);
        ClientInfo client = by == By.OPERATOR || by == By.APPLICATION ? null : record.client();
        return new OwnActivityDTO(
                record.id(),
                record.occurredAt(),
                record.event(),
                record.outcome(),
                by,
                client == null ? null : client.ipAddress(),
                client == null ? null : client.userAgent(),
                record.data());
    }

    private static By by(Actor actor, UUID userId) {
        return switch (actor.type()) {
            case USER -> userId.equals(actor.id()) ? By.YOU : By.OPERATOR;
            case API_KEY -> userId.equals(actor.id()) ? By.YOUR_KEY : By.OPERATOR;
            case OPERATOR -> userId.equals(actor.id()) ? By.YOU : By.OPERATOR;
            case APPLICATION, DELEGATED -> By.APPLICATION;
            case SYSTEM -> By.SYSTEM;
            case ANONYMOUS -> By.UNKNOWN;
        };
    }
}
