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
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class InboxRepositoryJdbc implements InboxRepository, HasOldRows {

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
                .onConflictDoNothing()
                .toSql()) > 0;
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
                .filterBetween("received_at", filter.getReceivedAtMin(), filter.getReceivedAtMax());
        return jdbc.page(select, filter, InboxColumn.RECEIVED_AT, InboxRepositoryJdbc::mapRow);
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "received_at", retentions.of(History.INBOX));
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
                rs.getString("traceparent"));
    }
}
