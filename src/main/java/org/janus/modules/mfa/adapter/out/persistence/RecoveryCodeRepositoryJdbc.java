package org.janus.modules.mfa.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.mfa.port.out.RecoveryCodeRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RecoveryCodeRepositoryJdbc implements RecoveryCodeRepository, HasPersonalData {

    private static final String TABLE = "mfa_recovery_codes";

    private final JdbcExecutor jdbc;

    @Override
    public void insertAll(UUID userId, List<String> hashes) {
        hashes.forEach(hash ->
                jdbc.execute(new Insert(TABLE).set("user_id", userId).set("code_hash", hash).toSql()));
    }

    @Override
    public boolean use(UUID userId, String hash, OffsetDateTime at) {
        return jdbc.execute(new Update(TABLE)
                .set("is_used", true)
                .set("used_at", at)
                .where("user_id", userId)
                .where("code_hash", hash)
                .where("is_used", false)
                .toSql()) > 0;
    }

    @Override
    public long countUnused(UUID userId) {
        return jdbc.count(new Select(TABLE).where("user_id", userId).where("is_used", false).toCount());
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jdbc.execute(new Delete(TABLE).where("user_id", userId).toSql());
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted("mfa_recovery_codes")
                .withName("recoveryCodes")
                .copying("created_at", "used_at");
    }
}
