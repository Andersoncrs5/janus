package org.janus.modules.keys.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class SigningKeyRepositoryJdbc extends GenericJdbcRepository<SigningKeyEntity> implements SigningKeyRepository {

    @Override
    public Optional<SigningKeyEntity> findByKid(String kid) {
        return first(select().where("kid", kid));
    }

    @Override
    public Optional<SigningKeyEntity> findByKidForUpdate(String kid) {
        return first(select().where("kid", kid).forUpdate());
    }

    @Override
    public List<SigningKeyEntity> findPublished() {
        return list(select()
                .and("revoked_at IS NULL")
                .and("expires_at IS NULL OR expires_at > CURRENT_TIMESTAMP")
                .orderBy("active_from"));
    }

    @Override
    public int expireOthers(String kid, OffsetDateTime expiresAt) {
        return execute(update()
                .set("expires_at", expiresAt)
                .and("kid <> ?", kid)
                .and("expires_at IS NULL"));
    }

    @Override
    protected String getTableName() {
        return "signing_keys";
    }

    @Override
    protected void writeColumns(SigningKeyEntity key, Columns columns) {
        columns.setOnInsert("kid", key.getKid())
                .setOnInsert("algorithm", key.getAlgorithm())
                .setOnInsert("public_key", key.getPublicKey())
                .set("private_key", key.getPrivateKey())
                .set("active_from", key.getActiveFrom())
                .set("expires_at", key.getExpiresAt())
                .set("revoked_at", key.getRevokedAt());
    }

    @Override
    protected SigningKeyEntity mapRow(ResultSet rs) throws SQLException {
        SigningKeyEntity key = new SigningKeyEntity();
        mapBaseFields(key, rs);
        key.setKid(rs.getString("kid"));
        key.setAlgorithm(rs.getString("algorithm"));
        key.setPublicKey(rs.getString("public_key"));
        key.setPrivateKey(rs.getString("private_key"));
        key.setActiveFrom(rs.getObject("active_from", OffsetDateTime.class));
        key.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        key.setRevokedAt(rs.getObject("revoked_at", OffsetDateTime.class));
        return key;
    }
}
