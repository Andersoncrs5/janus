package org.janus.modules.reliability.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.jsonb;

@ApplicationScoped
@RequiredArgsConstructor
public class OutboxRepositoryJdbc implements OutboxRepository, HasQueue, HasPersonalData {

    private static final String TABLE = "outbox";

    private final JdbcExecutor jdbc;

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
    public List<OutboxEvent> findOldest(int limit, Set<String> pausedTopics) {
        Select oldest = new Select(TABLE)
                .and("topic <> ALL (?)", (Object) pausedTopics.toArray(String[]::new))
                .orderBy("position")
                .limit(limit);
        return jdbc.list(oldest.toSql(), rs -> new OutboxEvent(
                rs.getObject("id", UUID.class),
                rs.getString("topic"),
                rs.getString("type"),
                rs.getString("subject"),
                rs.getString("data"),
                rs.getObject("occurred_at", OffsetDateTime.class),
                rs.getString("traceparent")));
    }

    @Override
    public void delete(List<UUID> ids) {
        jdbc.execute(new Delete(TABLE).whereIn("id", ids).toSql());
    }

    @Override
    public long count() {
        return jdbc.count(new Select(TABLE).toCount());
    }

    @Override
    public Queue queue() {
        return new Queue("events", TABLE, "occurred_at", "TRUE");
    }

    /**
     * What waits says who the user was. The others hear that the user is gone, and need nothing else.
     */
    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("outbox").withWhose("""
                subject = CAST(me AS TEXT) AND type <> 'user.deleted'
                AND (type LIKE 'user.%' OR type LIKE 'notification.%')""");
    }
}
