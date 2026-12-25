package org.janus.modules.sso.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.sso.domain.session.BrowserSession;
import org.janus.modules.sso.port.out.BrowserSessionRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.Update;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class BrowserSessionRepositoryJdbc implements BrowserSessionRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "browser_sessions";

    private final JdbcExecutor jdbc;
    private final SessionProperties properties;

    @Override
    public void insert(String tokenHash, BrowserSession session) {
        jdbc.execute(new Insert(TABLE)
                .set("user_id", session.userId())
                .set("session_id", session.sessionId())
                .set("token_hash", tokenHash)
                .set("stays_logged_in", session.staysLoggedIn())
                .set("last_used_at", session.lastUsedAt())
                .toSql());
    }

    @Override
    public Optional<BrowserSession> find(String tokenHash) {
        return jdbc.first(
                new Select(TABLE).where("token_hash", tokenHash).toSql(), BrowserSessionRepositoryJdbc::mapRow);
    }

    @Override
    public void use(String tokenHash, OffsetDateTime now) {
        jdbc.execute(new Update(TABLE).set("last_used_at", now).where("token_hash", tokenHash).toSql());
    }

    @Override
    public Optional<BrowserSession> delete(String tokenHash) {
        return jdbc.first(
                new Delete(TABLE).where("token_hash", tokenHash).returning("*").toSql(),
                BrowserSessionRepositoryJdbc::mapRow);
    }

    /**
     * No session lasts longer than this, so nobody can go on with it.
     */
    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("browser_sessions");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "created_at", properties.lifetime());
    }

    private static BrowserSession mapRow(ResultSet rs) throws SQLException {
        return new BrowserSession(
                rs.getObject("user_id", UUID.class),
                rs.getObject("session_id", UUID.class),
                rs.getBoolean("stays_logged_in"),
                rs.getObject("last_used_at", OffsetDateTime.class));
    }
}
