package org.janus.modules.passkey.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.port.out.PasskeyChallengeRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class PasskeyChallengeRepositoryJdbc implements PasskeyChallengeRepository, HasOldRows, HasPersonalData {

    private static final String TABLE = "passkey_challenges";

    private final JdbcExecutor jdbc;

    @Override
    public void insert(Ceremony ceremony, @Nullable UUID userId, String challengeHash, OffsetDateTime expiresAt) {
        jdbc.execute(new Insert(TABLE)
                .set("ceremony", ceremony.name())
                .set("user_id", userId)
                .set("challenge_hash", challengeHash)
                .set("expires_at", expiresAt)
                .toSql());
    }

    @Override
    public boolean delete(Ceremony ceremony, @Nullable UUID userId, String challengeHash, OffsetDateTime now) {
        return jdbc.execute(new Delete(TABLE)
                .where("challenge_hash", challengeHash)
                .where("ceremony", ceremony.name())
                .and("user_id IS NOT DISTINCT FROM ?", userId)
                .and("expires_at > ?", now)
                .toSql()) > 0;
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("passkey_challenges");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "expires_at", Duration.ZERO);
    }
}
