package org.janus.modules.audit.adapter.in.web;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.infrastructure.web.Csv;

import java.util.Locale;

import static java.util.Objects.requireNonNullElse;

/**
 * How the exported records are written.
 */
@Getter
@RequiredArgsConstructor
public enum AuditExportFormat {

    /**
     * A JSON object in each line, with the hashes. It is the one to keep, because everybody can check it.
     */
    NDJSON("application/x-ndjson", "") {
        @Override
        public String line(ChainedRecord record) {
            return record.toJson() + "\n";
        }
    },

    /**
     * For a spreadsheet.
     */
    CSV("text/csv; charset=utf-8", Csv.line("position", "occurredAt", "event", "outcome", "actorType", "actorId",
            "credentialId", "actingAs", "subject", "ipAddress", "userAgent", "traceId", "data")) {
        @Override
        public String line(ChainedRecord chained) {
            AuditRecord record = chained.signed().record();
            ClientInfo client = requireNonNullElse(record.client(), new ClientInfo(null, null));
            return Csv.line(chained.place().position(), record.occurredAt().toInstant(), record.event(), record.outcome(),
                    record.actor().type(), record.actor().id(), record.actor().credentialId(),
                    record.actor().actingAs(), record.subject(),
                    client.ipAddress(), client.userAgent(), record.traceId(), record.data());
        }
    };

    private final String mediaType;

    /**
     * What comes before the first record.
     */
    private final String header;

    public abstract String line(ChainedRecord record);

    public String fileName() {
        return "audit-log." + name().toLowerCase(Locale.ROOT);
    }

    /**
     * Reads the parameter of the query.
     */
    public static AuditExportFormat fromString(String name) {
        return valueOf(name.toUpperCase(Locale.ROOT));
    }
}
