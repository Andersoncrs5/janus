package org.janus.modules.authentication.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.properties.HousekeepingProperties;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
public class LoginAttemptRepositoryJdbc extends GenericJdbcRepository<LoginAttemptEntity> implements LoginAttemptRepository, HasOldRows {

    @Inject
    HousekeepingProperties housekeeping;

    @Override
    public long countFailuresInARow(UUID userId, OffsetDateTime since) {
        return jdbc.count(select()
                .where("user_id", userId)
                .where("success", false)
                .and("failure_reason <> 'mfa_required'")
                .and("created_at > ?", since)
                .and("""
                        NOT EXISTS (SELECT 1 FROM login_attempts later
                                    WHERE later.user_id = login_attempts.user_id AND later.success
                                      AND later.created_at > login_attempts.created_at)""")
                .toCount());
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(getTableName(), "created_at", housekeeping.keepAccessRecordsFor());
    }

    @Override
    protected String getTableName() {
        return LoginAttemptEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(LoginAttemptEntity attempt, Columns columns) {
        columns.set("user_id", attempt.getUserId())
                .set("email_attempted", attempt.getEmailAttempted())
                .set("ip_address", attempt.getIpAddress())
                .set("user_agent", attempt.getUserAgent())
                .set("success", requireNonNullElse(attempt.getSuccess(), false))
                .set("failure_reason", attempt.getFailureReason());
    }

    @Override
    protected LoginAttemptEntity mapRow(ResultSet rs) throws SQLException {
        LoginAttemptEntity attempt = new LoginAttemptEntity();
        mapBaseFields(attempt, rs);
        attempt.setUserId(rs.getObject("user_id", UUID.class));
        attempt.setEmailAttempted(rs.getString("email_attempted"));
        attempt.setIpAddress(rs.getString("ip_address"));
        attempt.setUserAgent(rs.getString("user_agent"));
        attempt.setSuccess(rs.getBoolean("success"));
        attempt.setFailureReason(rs.getString("failure_reason"));
        return attempt;
    }
}
