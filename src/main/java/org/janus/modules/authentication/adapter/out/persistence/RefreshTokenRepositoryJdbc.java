package org.janus.modules.authentication.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
public class RefreshTokenRepositoryJdbc extends GenericJdbcRepository<RefreshTokenEntity> implements RefreshTokenRepository {

    @Override
    public Optional<RefreshTokenEntity> findByTokenHash(String tokenHash) {
        return first(select().where("token_hash", tokenHash));
    }

    @Override
    public Optional<RefreshTokenEntity> findLatestBySessionId(UUID sessionId) {
        return first(select().where("session_id", sessionId).orderBy("created_at DESC"));
    }

    @Override
    public boolean existsActiveBySessionId(UUID sessionId) {
        return exists(select()
                .where("session_id", sessionId)
                .where("is_revoked", false)
                .where("is_used", false)
                .and("expires_at > CURRENT_TIMESTAMP"));
    }

    @Override
    public int revokeById(UUID id) {
        return execute(revoke().where("id", id));
    }

    @Override
    public int revokeAllBySessionId(UUID sessionId) {
        return execute(revoke().where("session_id", sessionId));
    }

    @Override
    public int revokeAllByUserId(UUID userId) {
        return execute(revoke().where("user_id", userId));
    }

    @Override
    public int revokeFamilyBySessionId(UUID sessionId) {
        return revokeAllBySessionId(sessionId);
    }

    private Update revoke() {
        return update().set("is_revoked", true).where("is_revoked", false);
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
                .set("is_used", requireNonNullElse(token.getIsUsed(), false))
                .set("replaced_by_token_id", token.getReplacedByTokenId())
                .set("is_revoked", requireNonNullElse(token.getIsRevoked(), false))
                .set("expires_at", token.getExpiresAt());
    }

    @Override
    protected RefreshTokenEntity mapRow(ResultSet rs) throws SQLException {
        RefreshTokenEntity token = new RefreshTokenEntity();
        mapBaseFields(token, rs);
        token.setSessionId(rs.getObject("session_id", UUID.class));
        token.setUserId(rs.getObject("user_id", UUID.class));
        token.setTokenHash(rs.getString("token_hash"));
        token.setIsUsed(rs.getBoolean("is_used"));
        token.setReplacedByTokenId(rs.getObject("replaced_by_token_id", UUID.class));
        token.setIsRevoked(rs.getBoolean("is_revoked"));
        token.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        return token;
    }
}
