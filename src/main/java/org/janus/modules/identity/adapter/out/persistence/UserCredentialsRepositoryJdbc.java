package org.janus.modules.identity.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class UserCredentialsRepositoryJdbc extends GenericJdbcRepository<UserCredentialsEntity>
        implements UserCredentialsRepository, HasPersonalData {

    @Override
    public Optional<UserCredentialsEntity> findByUserId(UUID userId) {
        return first(select().where("user_id", userId));
    }

    @Override
    public void replaceHash(UUID userId, String hash, String newHash) {
        execute(update().set("password_hash", newHash).where("user_id", userId).where("password_hash", hash));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName());
    }

    @Override
    protected String getTableName() {
        return UserCredentialsEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(UserCredentialsEntity credentials, Columns columns) {
        columns.set("user_id", credentials.getUserId())
                .set("password_hash", credentials.getPasswordHash());
    }

    @Override
    protected UserCredentialsEntity mapRow(ResultSet rs) throws SQLException {
        UserCredentialsEntity credentials = new UserCredentialsEntity();
        mapBaseFields(credentials, rs);
        credentials.setUserId(rs.getObject("user_id", UUID.class));
        credentials.setPasswordHash(rs.getString("password_hash"));
        return credentials;
    }
}
