package org.janus.modules.audit.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.record.Actor;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.domain.record.Outcome;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.json;

@ApplicationScoped
@RequiredArgsConstructor
public class AuditLogRepositoryJdbc implements AuditLogRepository {

    private static final String TABLE = "audit_logs";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(AuditRecord record) {
        ClientInfo client = requireNonNullElse(record.client(), new ClientInfo(null, null));
        jdbc.execute(new Insert(TABLE)
                .set("occurred_at", record.occurredAt())
                .set("event", record.event())
                .set("outcome", record.outcome().name())
                .set("actor_type", record.actor().type().name())
                .set("actor_id", record.actor().id())
                .set("credential_id", record.actor().credentialId())
                .set("subject", record.subject())
                .set("ip_address", client.ipAddress())
                .set("user_agent", client.userAgent())
                .set("trace_id", record.traceId())
                .set("data", json(record.data()))
                .toSql());
    }

    @Override
    public List<AuditRecord> find(AuditFilter filter, @Nullable Long before, int limit) {
        Select select = withEvent(new Select(TABLE), filter.event())
                .filterEqual("outcome", filter.outcome() == null ? null : filter.outcome().name())
                .filterEqual("actor_id", filter.actorId())
                .filterEqual("subject", filter.subject())
                .filterEqual("ip_address", filter.ipAddress())
                .filterFrom("occurred_at", filter.from())
                .filterTo("occurred_at", filter.to());
        if (before != null) {
            select.and("id < ?", before);
        }
        return jdbc.list(select.orderBy("id DESC").limit(limit).toSql(), AuditLogRepositoryJdbc::recordOf);
    }

    private static Select withEvent(Select select, @Nullable String event) {
        return event != null && event.endsWith("*")
                ? select.filterStartsWith("event", event.substring(0, event.length() - 1))
                : select.filterEqual("event", event);
    }

    private static AuditRecord recordOf(ResultSet rs) throws SQLException {
        String ipAddress = rs.getString("ip_address");
        String userAgent = rs.getString("user_agent");
        return AuditRecord.builder()
                .id(rs.getLong("id"))
                .occurredAt(rs.getObject("occurred_at", OffsetDateTime.class))
                .event(rs.getString("event"))
                .outcome(Outcome.valueOf(rs.getString("outcome")))
                .actor(new Actor(
                        Actor.Type.valueOf(rs.getString("actor_type")),
                        rs.getObject("actor_id", UUID.class),
                        rs.getObject("credential_id", UUID.class)))
                .subject(rs.getString("subject"))
                .client(ipAddress == null && userAgent == null ? null : new ClientInfo(ipAddress, userAgent))
                .traceId(rs.getString("trace_id"))
                .data(rs.getString("data"))
                .build();
    }
}
