package org.janus.modules.reliability.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.outbox.OutboxColumn;
import org.janus.modules.reliability.application.dto.outbox.OutboxFilterDTO;
import org.janus.modules.reliability.domain.outbox.OutboxEntry;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.domain.outbox.OutboxStatus;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retentions;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.jsonb;

@ApplicationScoped
@RequiredArgsConstructor
public class OutboxRepositoryJdbc implements OutboxRepository, HasQueue, HasOldRows, HasPersonalData {

    private static final String TABLE = "outbox";

    /**
     * As in the index, so that the ones that are done cost nothing.
     */
    private static final String WAITING = "status = 'waiting'";

    private final JdbcExecutor jdbc;
    private final Retentions retentions;

    @Override
    public void insert(OutboxEvent event) {
        jdbc.execute(new Insert(TABLE)
                .set("id", event.id())
                .set("topic", event.topic())
                .set("type", event.type())
                .set("subject", event.subject())
                .set("data", jsonb(event.data()))
                .set("occurred_at", event.occurredAt())
                .set("traceparent", event.traceparent())
                .toSql());
    }

    @Override
    public void insertAgain(OutboxEvent event) {
        jdbc.execute(new Delete(TABLE).where("id", event.id()).where("status", OutboxStatus.REFUSED).toSql());
        insert(event);
    }

    @Override
    public List<OutboxEvent> findOldest(int limit, Set<String> pausedTopics) {
        Select oldest = new Select(TABLE)
                .and(WAITING)
                .and("topic <> ALL (?)", (Object) pausedTopics.toArray(String[]::new))
                .orderBy("position")
                .limit(limit);
        return jdbc.list(oldest.toSql(), OutboxRepositoryJdbc::eventIn);
    }

    @Override
    public void settle(List<UUID> ids, OutboxStatus status, OffsetDateTime now) {
        jdbc.execute(new SqlStatement("""
                UPDATE outbox SET status = ?, settled_at = ?,
                data = CASE jsonb_typeof(data) WHEN 'string' THEN NULL ELSE data END WHERE id = ANY (?)""",
                List.of(status, now, ids.toArray(UUID[]::new))));
    }

    @Override
    public Page<OutboxEntry> findAll(OutboxFilterDTO filter) {
        Select select = new Select(TABLE)
                .filterCode("topic", filter.getTopic(), filter.getTopicMatch())
                .filterCode("type", filter.getType(), filter.getTypeMatch())
                .filterCode("subject", filter.getSubject(), filter.getSubjectMatch())
                .filterEqual("status", filter.getStatus())
                .filterBetween("occurred_at", filter.getOccurredAtMin(), filter.getOccurredAtMax())
                .filterBetween("settled_at", filter.getSettledAtMin(), filter.getSettledAtMax());
        return jdbc.page(select, filter, OutboxColumn.OCCURRED_AT, OutboxRepositoryJdbc::mapRow);
    }

    @Override
    public Optional<OutboxEntry> findById(UUID id) {
        return jdbc.first(new Select(TABLE).where("id", id).toSql(), OutboxRepositoryJdbc::mapRow);
    }

    @Override
    public long count() {
        return jdbc.count(new Select(TABLE).and(WAITING).toCount());
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "settled_at", retentions.of(History.OUTBOX));
    }

    @Override
    public Queue queue() {
        return new Queue("events", TABLE, "occurred_at", WAITING);
    }

    /**
     * They say who the user was. The others hear that the user is gone, and need nothing else.
     */
    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("outbox").withWhose("""
                subject = CAST(me AS TEXT) AND type <> 'user.deleted'
                AND (type LIKE 'user.%' OR type LIKE 'notification.%')""");
    }

    private static OutboxEntry mapRow(ResultSet rs) throws SQLException {
        return new OutboxEntry(eventIn(rs), EnumValue.of(OutboxStatus.class, rs.getString("status")),
                rs.getObject("settled_at", OffsetDateTime.class));
    }

    private static OutboxEvent eventIn(ResultSet rs) throws SQLException {
        return new OutboxEvent(
                rs.getObject("id", UUID.class),
                rs.getString("topic"),
                rs.getString("type"),
                rs.getString("subject"),
                rs.getString("data"),
                rs.getObject("occurred_at", OffsetDateTime.class),
                rs.getString("traceparent"));
    }
}
