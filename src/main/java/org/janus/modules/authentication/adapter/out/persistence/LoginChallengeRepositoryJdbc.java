package org.janus.modules.authentication.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class LoginChallengeRepositoryJdbc implements LoginChallengeRepository, HasOldRows {

    private static final String TABLE = "login_challenges";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(UUID userId, String tokenHash, OffsetDateTime expiresAt) {
        jdbc.execute(new Insert(TABLE)
                .set("user_id", userId)
                .set("token_hash", tokenHash)
                .set("expires_at", expiresAt)
                .toSql());
    }

    @Override
    public Optional<UUID> findUserId(String tokenHash, OffsetDateTime now) {
        return jdbc.first(
                new Select(TABLE).where("token_hash", tokenHash).and("expires_at > ?", now).toSql(),
                rs -> rs.getObject("user_id", UUID.class));
    }

    @Override
    public boolean delete(String tokenHash) {
        return jdbc.execute(new Delete(TABLE).where("token_hash", tokenHash).toSql()) > 0;
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jdbc.execute(new Delete(TABLE).where("user_id", userId).toSql());
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ZERO);
    }
}
