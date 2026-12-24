package org.janus.modules.notification.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.modules.notification.port.out.EmailRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class EmailRepositoryJdbc implements EmailRepository, HasOldRows {

    private static final String TABLE = "emails";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(QueuedEmail email) {
        jdbc.execute(new Insert(TABLE)
                .set("id", email.id())
                .set("content", email.content())
                .set("attempts", email.attempts())
                .set("next_attempt_at", email.nextAttemptAt())
                .set("expires_at", email.expiresAt())
                .toSql());
    }

    @Override
    public Optional<QueuedEmail> claim(OffsetDateTime now, OffsetDateTime claimedUntil) {
        return jdbc.first(new Update(TABLE)
                .setExpression("attempts = attempts + 1")
                .set("next_attempt_at", claimedUntil)
                .and("""
                        id = (SELECT id FROM emails
                              WHERE next_attempt_at <= ? AND expires_at > ?
                              ORDER BY next_attempt_at
                              LIMIT 1
                              FOR UPDATE SKIP LOCKED)""", now, now)
                .returning("*")
                .toSql(), EmailRepositoryJdbc::mapRow);
    }

    @Override
    public void postpone(UUID id, OffsetDateTime nextAttemptAt) {
        jdbc.execute(new Update(TABLE).set("next_attempt_at", nextAttemptAt).where("id", id).toSql());
    }

    @Override
    public void delete(UUID id) {
        jdbc.execute(new Delete(TABLE).where("id", id).toSql());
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
                rs.getObject("next_attempt_at", OffsetDateTime.class),
                rs.getObject("expires_at", OffsetDateTime.class));
    }
}
