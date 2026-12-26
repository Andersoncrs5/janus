package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.logout.ApplicationLogin;
import org.janus.modules.oauth.domain.logout.LogoutNotice;
import org.janus.modules.oauth.port.out.LogoutNoticeRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.WaitingRows;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class LogoutNoticeRepositoryJdbc implements LogoutNoticeRepository, HasOldRows, HasQueue, HasPersonalData {

    private static final String TABLE = "oauth_logout_notices";
    private static final WaitingRows ROWS = new WaitingRows(TABLE);

    private final JdbcExecutor jdbc;

    @Override
    public void insert(LogoutNotice notice) {
        jdbc.execute(new Insert(TABLE)
                .set("id", notice.id())
                .set("oauth_client_id", notice.login().clientId())
                .set("user_id", notice.login().userId())
                .set("session_id", notice.login().sessionId())
                .set("attempts", notice.attempts())
                .set("created_at", notice.createdAt())
                .set("next_attempt_at", notice.nextAttemptAt())
                .set("expires_at", notice.expiresAt())
                .set("traceparent", notice.traceparent())
                .toSql());
    }

    @Override
    public List<LogoutNotice> claim(OffsetDateTime now, OffsetDateTime claimedUntil, int limit) {
        return jdbc.list(ROWS.claim(now, claimedUntil, limit), LogoutNoticeRepositoryJdbc::mapRow);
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
    public PersonalData personalData() {
        return PersonalData.kept("oauth_logout_notices",
                "The applications still have to hear that the user is out. It is over in a few hours");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ZERO);
    }

    private static LogoutNotice mapRow(ResultSet rs) throws SQLException {
        return new LogoutNotice(
                rs.getObject("id", UUID.class),
                new ApplicationLogin(
                        rs.getObject("oauth_client_id", UUID.class),
                        rs.getObject("user_id", UUID.class),
                        rs.getObject("session_id", UUID.class)),
                rs.getInt("attempts"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("next_attempt_at", OffsetDateTime.class),
                rs.getObject("expires_at", OffsetDateTime.class),
                rs.getString("traceparent"));
    }

    @Override
    public Queue queue() {
        return new Queue("logout-notices", TABLE, "created_at", "expires_at > now()");
    }
}
