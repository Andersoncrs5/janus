package org.janus.modules.notification.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.WaitingRows;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class EmailRepositoryJdbc implements EmailRepository, HasOldRows, HasQueue {

    private static final String TABLE = "emails";
    private static final WaitingRows ROWS = new WaitingRows(TABLE);

    private final JdbcExecutor jdbc;

    @Override
    public void insert(QueuedEmail email) {
        jdbc.execute(new Insert(TABLE)
                .set("id", email.id())
                .set("content", email.content())
                .set("attempts", email.attempts())
                .set("created_at", email.createdAt())
                .set("next_attempt_at", email.nextAttemptAt())
                .set("expires_at", email.expiresAt())
                .set("traceparent", email.traceparent())
                .toSql());
    }

    @Override
    public Optional<QueuedEmail> claim(OffsetDateTime now, OffsetDateTime claimedUntil) {
        return jdbc.first(ROWS.claim(now, claimedUntil, 1), EmailRepositoryJdbc::mapRow);
    }

    @Override
    public void postpone(UUID id, OffsetDateTime nextAttemptAt) {
        jdbc.execute(ROWS.postpone(id, nextAttemptAt));
    }

    @Override
    public void delete(UUID id) {
        jdbc.execute(ROWS.delete(id));
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ZERO);
    }

    private static QueuedEmail mapRow(ResultSet rs) throws SQLException {
        return new QueuedEmail(
                rs.getObject("id", UUID.class),
                rs.getString("content"),
                rs.getInt("attempts"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("next_attempt_at", OffsetDateTime.class),
                rs.getObject("expires_at", OffsetDateTime.class),
                rs.getString("traceparent"));
    }

    @Override
    public Queue queue() {
        return new Queue("emails", TABLE, "created_at", "expires_at > now()");
    }
}
