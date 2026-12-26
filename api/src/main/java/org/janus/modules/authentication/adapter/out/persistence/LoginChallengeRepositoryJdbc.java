package org.janus.modules.authentication.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class LoginChallengeRepositoryJdbc implements LoginChallengeRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "login_challenges";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(WaitingLogin login, String tokenHash, OffsetDateTime expiresAt) {
        jdbc.execute(new Insert(TABLE)
                .set("user_id", login.userId())
                .set("first_factor", login.firstFactor())
                .set("token_hash", tokenHash)
                .set("expires_at", expiresAt)
                .toSql());
    }

    @Override
    public Optional<WaitingLogin> find(String tokenHash, OffsetDateTime now) {
        return jdbc.first(
                new Select(TABLE).where("token_hash", tokenHash).and("expires_at > ?", now).toSql(),
                rs -> new WaitingLogin(
                        rs.getObject("user_id", UUID.class),
                        EnumValue.of(AuthenticationMethod.class, rs.getString("first_factor"))));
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
    public PersonalData personalData() {
        return PersonalData.deleted("login_challenges");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ZERO);
    }
}
