package org.janus.modules.audit.adapter.out.persistence;

import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.enums.EnumValue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Reads the rows of the table of the records.
 */
final class AuditRows {

    static final String TABLE = "audit_logs";

    private AuditRows() {
    }

    static AuditRecord recordOf(ResultSet rs) throws SQLException {
        String ipAddress = rs.getString("ip_address");
        String userAgent = rs.getString("user_agent");
        return AuditRecord.builder()
                .id(rs.getLong("id"))
                .occurredAt(rs.getObject("occurred_at", OffsetDateTime.class))
                .event(rs.getString("event"))
                .outcome(EnumValue.of(Outcome.class, rs.getString("outcome")))
                .actor(new Actor(
                        EnumValue.of(Actor.Type.class, rs.getString("actor_type")),
                        rs.getObject("actor_id", UUID.class),
                        rs.getObject("credential_id", UUID.class),
                        rs.getObject("acting_as", UUID.class)))
                .subject(rs.getString("subject"))
                .client(ipAddress == null && userAgent == null ? null : new ClientInfo(ipAddress, userAgent))
                .traceId(rs.getString("trace_id"))
                .data(rs.getString("data"))
                .build();
    }

    static SignedRecord signedRecordOf(ResultSet rs) throws SQLException {
        return new SignedRecord(recordOf(rs), rs.getString("signature"));
    }

    static ChainedRecord chainedRecordOf(ResultSet rs) throws SQLException {
        return new ChainedRecord(
                signedRecordOf(rs),
                new ChainPlace(rs.getLong("position") - 1, rs.getString("previous_hash")),
                rs.getString("hash"));
    }
}
