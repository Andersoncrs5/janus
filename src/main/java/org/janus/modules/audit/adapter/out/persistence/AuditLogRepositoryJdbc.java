package org.janus.modules.audit.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.chain.SignedRecord;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.util.List;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.json;

@ApplicationScoped
@RequiredArgsConstructor
public class AuditLogRepositoryJdbc implements AuditLogRepository, HasPersonalData {

    private final JdbcExecutor jdbc;

    @Override
    public void insert(SignedRecord signed) {
        AuditRecord record = signed.record();
        ClientInfo client = requireNonNullElse(record.client(), new ClientInfo(null, null));
        jdbc.execute(new Insert(AuditRows.TABLE)
                .set("occurred_at", record.occurredAt())
                .set("event", record.event())
                .set("outcome", record.outcome())
                .set("actor_type", record.actor().type())
                .set("actor_id", record.actor().id())
                .set("credential_id", record.actor().credentialId())
                .set("acting_as", record.actor().actingAs())
                .set("subject", record.subject())
                .set("ip_address", client.ipAddress())
                .set("user_agent", client.userAgent())
                .set("trace_id", record.traceId())
                .set("data", json(record.data()))
                .set("signature", signed.signature())
                .toSql());
    }

    @Override
    public List<AuditRecord> find(AuditFilter filter, @Nullable Long before, int limit) {
        Select select = select(filter);
        if (before != null) {
            select.and("id < ?", before);
        }
        return jdbc.list(select.orderBy("id DESC").limit(limit).toSql(), AuditRows::recordOf);
    }

    @Override
    public List<ChainedRecord> findInOrder(AuditFilter filter, long after, int limit) {
        return jdbc.list(select(filter).and("position > ?", after).orderBy("position").limit(limit).toSql(),
                AuditRows::chainedRecordOf);
    }

    private static Select select(AuditFilter filter) {
        Select select = new Select(AuditRows.TABLE);
        if (filter.involving() != null) {
            UUID user = filter.involving();
            select.and("(actor_id = ? OR acting_as = ? OR subject = ?)", user, user, user.toString());
        }
        return select
                .filterCode("event", filter.event(), filter.eventMatch())
                .filterEqual("outcome", filter.outcome())
                .filterEqual("actor_id", filter.actorId())
                .filterEqual("acting_as", filter.actingAs())
                .filterCode("subject", filter.subject(), filter.subjectMatch())
                .filterEqual("ip_address", filter.ipAddress())
                .filterEqual("trace_id", filter.traceId())
                .filterBetween("occurred_at", filter.from(), filter.to());
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.kept(AuditRows.TABLE, "What happened, without names: KEEP_AUDIT_LOG_FOR")
                .withName("activity")
                .withWhose("(actor_id = me OR acting_as = me OR subject = CAST(me AS TEXT))")
                .copying("occurred_at", "event", "outcome",
                        "COALESCE(actor_id = me, FALSE) AS by_you",
                        "CASE WHEN actor_id = me OR actor_type = 'anonymous' THEN ip_address END AS ip_address");
    }
}
