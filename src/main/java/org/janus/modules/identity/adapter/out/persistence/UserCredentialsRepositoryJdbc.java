package org.janus.modules.identity.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.port.out.UserCredentialsRepository;
import org.janus.shared.domain.enums.PasswordAlgorithmEnum;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
public class UserCredentialsRepositoryJdbc extends GenericJdbcRepository<UserCredentialsEntity> implements UserCredentialsRepository {

    @Override
    public Optional<UserCredentialsEntity> findByUserId(UUID userId) {
        return first(select().where("user_id", userId));
    }

    @Override
    public boolean existsByUserId(UUID userId) {
        return exists(select().where("user_id", userId));
    }

    @Override
    public boolean deleteByUserId(UUID userId) {
        return execute(softDelete().where("user_id", userId)) > 0;
    }

    @Override
    protected String getTableName() {
        return UserCredentialsEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(UserCredentialsEntity credentials, Columns columns) {
        columns.set("user_id", credentials.getUserId())
                .set("password_hash", credentials.getPasswordHash())
                .set("algorithm", requireNonNullElse(
                        credentials.getAlgorithm(), PasswordAlgorithmEnum.ARGON2ID.getValue()));
    }

    @Override
    protected UserCredentialsEntity mapRow(ResultSet rs) throws SQLException {
        UserCredentialsEntity credentials = new UserCredentialsEntity();
        mapBaseFields(credentials, rs);
        credentials.setUserId(rs.getObject("user_id", UUID.class));
        credentials.setPasswordHash(rs.getString("password_hash"));
        credentials.setAlgorithm(rs.getString("algorithm"));
        return credentials;
    }
}
