package org.janus.modules.authentication.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class RefreshTokenRepositoryJdbc extends GenericJdbcRepository<RefreshTokenEntity>
        implements RefreshTokenRepository, HasOldRows, HasPersonalData {

    @Override
    public Optional<RefreshTokenEntity> findByTokenHash(String tokenHash) {
        return first(select().where("token_hash", tokenHash));
    }

    @Override
    public Optional<RefreshTokenEntity> findUsableForUpdate(String tokenHash, OffsetDateTime now) {
        return first(select()
                .where("token_hash", tokenHash)
                .and("used_at IS NULL")
                .and("expires_at > ?", now)
                .forUpdate());
    }

    @Override
    protected String getTableName() {
        return RefreshTokenEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(RefreshTokenEntity token, Columns columns) {
        columns.set("session_id", token.getSessionId())
                .set("user_id", token.getUserId())
                .set("token_hash", token.getTokenHash())
                .set("used_at", token.getUsedAt())
                .set("replaced_by_token_id", token.getReplacedByTokenId())
                .set("expires_at", token.getExpiresAt());
    }

    @Override
    protected RefreshTokenEntity mapRow(ResultSet rs) throws SQLException {
        RefreshTokenEntity token = new RefreshTokenEntity();
        mapBaseFields(token, rs);
        token.setSessionId(rs.getObject("session_id", UUID.class));
        token.setUserId(rs.getObject("user_id", UUID.class));
        token.setTokenHash(rs.getString("token_hash"));
        token.setUsedAt(rs.getObject("used_at", OffsetDateTime.class));
        token.setReplacedByTokenId(rs.getObject("replaced_by_token_id", UUID.class));
        token.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        return token;
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName());
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(getTableName(), "expires_at", Duration.ZERO);
    }
}
