package org.janus.modules.reliability.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.inbox.InboxColumn;
import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retentions;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.persistence.query.Update;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class InboxRepositoryJdbc implements InboxRepository, HasOldRows, HasQueue {

    private static final String TABLE = "inbox";

    private final JdbcExecutor jdbc;
    private final Retentions retentions;

    @Override
    public boolean insert(InboxMessage message) {
        return jdbc.execute(new Insert(TABLE)
                .set("id", message.id())
                .set("sender_id", message.senderId())
                .set("message_id", message.messageId())
                .set("source", message.source())
                .set("type", message.type())
                .set("status", message.status())
                .set("result_id", message.resultId())
                .set("code", message.code())
                .set("reason", message.reason())
                .set("received_at", message.receivedAt())
                .set("traceparent", message.traceparent())
                .set("waits", message.waits())
                .set("next_attempt_at", message.nextAttemptAt())
                .set("key_hash", message.keyHash())
                .set("content_hash", message.contentHash())
                .onConflictDoNothing()
                .toSql()) > 0;
    }

    @Override
    public void update(InboxMessage message) {
        jdbc.execute(new Update(TABLE)
                .set("status", message.status())
                .set("result_id", message.resultId())
                .set("code", message.code())
                .set("reason", message.reason())
                .set("waits", message.waits())
                .set("next_attempt_at", message.nextAttemptAt())
                .set("key_hash", message.keyHash())
                .set("content_hash", message.contentHash())
                .where("id", message.id())
                .toSql());
    }

    @Override
    public Optional<InboxMessage> findWaiting(UUID senderId, String messageId) {
        return jdbc.first(waiting(senderId, messageId).toSql(), InboxRepositoryJdbc::mapRow);
    }

    @Override
    public Optional<InboxMessage> findWaitingForUpdate(UUID senderId, String messageId) {
        return jdbc.first(waiting(senderId, messageId).forUpdate().toSql(), InboxRepositoryJdbc::mapRow);
    }

    private static Select waiting(UUID senderId, String messageId) {
        return new Select(TABLE)
                .where("sender_id", senderId)
                .where("message_id", messageId)
                .where("status", InboxStatus.WAITING);
    }

    @Override
    public int mostWaitsInFront(String keyHash, OffsetDateTime before) {
        return jdbc.first(new SqlStatement("""
                SELECT COALESCE(MAX(waits), 0) AS waits
                FROM inbox
                WHERE status = 'waiting' AND key_hash = ? AND received_at < ?
                """, List.of(keyHash, before)), rs -> rs.getInt("waits")).orElse(0);
    }

    @Override
    public void complete(UUID id, UUID resultId) {
        jdbc.execute(new Update(TABLE)
                .set("status", InboxStatus.COMPLETED)
                .set("result_id", resultId)
                .set("code", null)
                .set("reason", null)
                .where("id", id)
                .toSql());
    }

    @Override
    public Optional<InboxMessage> findById(UUID id) {
        return jdbc.first(new Select(TABLE).where("id", id).toSql(), InboxRepositoryJdbc::mapRow);
    }

    @Override
    public Page<InboxMessage> findAll(InboxFilterDTO filter) {
        Select select = new Select(TABLE)
                .filterEqual("sender_id", filter.getSenderId())
                .filterEqual("message_id", filter.getMessageId())
                .filterCode("type", filter.getType(), filter.getTypeMatch())
                .filterCode("source", filter.getSource(), filter.getSourceMatch())
                .filterEqual("status", filter.getStatus())
                .filterEqual("code", filter.getCode())
                .filterBetween("received_at", filter.getReceivedAtMin(), filter.getReceivedAtMax())
                .filterBetween("waits", filter.getWaitsMin(), filter.getWaitsMax())
                .filterBetween("next_attempt_at", filter.getNextAttemptAtMin(), filter.getNextAttemptAtMax());
        return jdbc.page(select, filter, InboxColumn.RECEIVED_AT, InboxRepositoryJdbc::mapRow);
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "received_at", retentions.of(History.INBOX));
    }

    @Override
    public Queue queue() {
        return new Queue("commands", TABLE, "received_at", "status = 'waiting'");
    }

    private static InboxMessage mapRow(ResultSet rs) throws SQLException {
        return new InboxMessage(
                rs.getObject("id", UUID.class),
                rs.getObject("sender_id", UUID.class),
                rs.getString("message_id"),
                rs.getString("source"),
                rs.getString("type"),
                EnumValue.of(InboxStatus.class, rs.getString("status")),
                rs.getObject("result_id", UUID.class),
                rs.getString("code"),
                rs.getString("reason"),
                rs.getObject("received_at", OffsetDateTime.class),
                rs.getString("traceparent"),
                rs.getInt("waits"),
                rs.getObject("next_attempt_at", OffsetDateTime.class),
                rs.getString("key_hash"),
                rs.getString("content_hash"));
    }
}
