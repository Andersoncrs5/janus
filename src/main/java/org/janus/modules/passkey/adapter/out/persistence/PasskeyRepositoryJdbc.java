package org.janus.modules.passkey.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.passkey.domain.ceremony.PasskeyUse;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Delete;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.textsOf;

@ApplicationScoped
public class PasskeyRepositoryJdbc extends GenericJdbcRepository<PasskeyEntity>
        implements PasskeyRepository, HasPersonalData {

    @Override
    public List<PasskeyEntity> findByUserId(UUID userId) {
        return list(select().where("user_id", userId).orderBy("created_at", "id"));
    }

    @Override
    public Optional<PasskeyEntity> findByCredentialId(String credentialId) {
        return first(select().where("credential_id", credentialId));
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jdbc.execute(new Delete(getTableName()).where("user_id", userId).toSql());
    }

    @Override
    public boolean recordUse(UUID id, PasskeyUse use, OffsetDateTime at) {
        return execute(update()
                .set("sign_count", use.signCount())
                .set("is_backed_up", use.backedUp())
                .set("last_used_at", at)
                .where("id", id)) > 0;
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName())
                .copying("created_at", "name", "is_backed_up", "last_used_at", "deleted_at");
    }

    @Override
    protected String getTableName() {
        return "passkeys";
    }

    @Override
    protected void writeColumns(PasskeyEntity passkey, Columns columns) {
        columns.setOnInsert("user_id", passkey.getUserId())
                .setOnInsert("credential_id", passkey.getCredentialId())
                .setOnInsert("public_key", passkey.getPublicKey())
                .setOnInsert("aaguid", passkey.getAaguid())
                .setOnInsert("transports", passkey.getTransports().toArray(String[]::new))
                .setOnInsert("is_backup_eligible", passkey.isBackupEligible())
                .set("sign_count", passkey.getSignCount())
                .set("is_backed_up", passkey.isBackedUp())
                .set("name", passkey.getName())
                .set("last_used_at", passkey.getLastUsedAt());
    }

    @Override
    protected PasskeyEntity mapRow(ResultSet rs) throws SQLException {
        PasskeyEntity passkey = new PasskeyEntity();
        mapBaseFields(passkey, rs);
        passkey.setUserId(rs.getObject("user_id", UUID.class));
        passkey.setCredentialId(rs.getString("credential_id"));
        passkey.setPublicKey(rs.getBytes("public_key"));
        passkey.setAaguid(rs.getObject("aaguid", UUID.class));
        passkey.setTransports(textsOf(rs, "transports"));
        passkey.setBackupEligible(rs.getBoolean("is_backup_eligible"));
        passkey.setSignCount(rs.getLong("sign_count"));
        passkey.setBackedUp(rs.getBoolean("is_backed_up"));
        passkey.setName(rs.getString("name"));
        passkey.setLastUsedAt(rs.getObject("last_used_at", OffsetDateTime.class));
        return passkey;
    }
}
