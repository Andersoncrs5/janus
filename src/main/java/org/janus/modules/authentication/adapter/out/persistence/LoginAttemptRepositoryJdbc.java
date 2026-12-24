package org.janus.modules.authentication.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
public class LoginAttemptRepositoryJdbc extends GenericJdbcRepository<LoginAttemptEntity> implements LoginAttemptRepository {

    @Override
    public long countFailedAttemptsByUserId(UUID userId, OffsetDateTime since) {
        return count(failuresSince(since).where("user_id", userId));
    }

    @Override
    public long countFailedAttemptsByIpAddress(String ipAddress, OffsetDateTime since) {
        return isBlank(ipAddress) ? 0 : count(failuresSince(since).where("ip_address", ipAddress));
    }

    @Override
    public long countFailedAttemptsByEmail(String email, OffsetDateTime since) {
        return isBlank(email) ? 0 : count(failuresSince(since).whereIgnoreCase("email_attempted", email));
    }

    @Override
    public List<LoginAttemptEntity> findRecentByUserId(UUID userId, int limit) {
        return list(latest(limit).where("user_id", userId));
    }

    @Override
    public List<LoginAttemptEntity> findRecentByIpAddress(String ipAddress, int limit) {
        return isBlank(ipAddress) ? List.of() : list(latest(limit).where("ip_address", ipAddress));
    }

    @Override
    public List<LoginAttemptEntity> findRecentByEmail(String email, int limit) {
        return isBlank(email) ? List.of() : list(latest(limit).whereIgnoreCase("email_attempted", email));
    }

    @Override
    public boolean existsSuccessfulAttemptByUserIdSince(UUID userId, OffsetDateTime since) {
        return exists(select().where("user_id", userId).where("success", true).filterFrom("created_at", since));
    }

    private Select failuresSince(OffsetDateTime since) {
        return select().where("success", false).filterFrom("created_at", since);
    }

    private Select latest(int limit) {
        return select().orderBy("created_at DESC").limit(limit);
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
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
