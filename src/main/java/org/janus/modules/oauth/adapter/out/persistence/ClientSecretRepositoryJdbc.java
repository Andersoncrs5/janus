package org.janus.modules.oauth.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class ClientSecretRepositoryJdbc extends GenericJdbcRepository<ClientSecretEntity>

        implements ClientSecretRepository {

    private static final String WORKS = "(expires_at IS NULL OR expires_at > ?)";

    @Override
    protected String getTableName() {
        return "oauth_client_secrets";
    }

    @Override
    protected void writeColumns(ClientSecretEntity secret, Columns columns) {
        columns.setOnInsert("oauth_client_id", secret.getClient())
                .setOnInsert("secret_start", secret.getStart())
                .setOnInsert("secret_hash", secret.getHash())
                .setOnInsert("expires_at", secret.getExpiresAt())
                .set("last_used_at", secret.getLastUsedAt());
    }

    @Override
    protected ClientSecretEntity mapRow(ResultSet rs) throws SQLException {
        ClientSecretEntity secret = new ClientSecretEntity();
        mapBaseFields(secret, rs);
        secret.setClient(rs.getObject("oauth_client_id", UUID.class));
        secret.setStart(rs.getString("secret_start"));
        secret.setHash(rs.getString("secret_hash"));
        secret.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        secret.setLastUsedAt(rs.getObject("last_used_at", OffsetDateTime.class));
        return secret;
    }

    @Override
    public List<ClientSecretEntity> findByClient(UUID clientId) {
        return list(select().where("oauth_client_id", clientId).orderBy("created_at DESC", "id"));
    }

    @Override
    public long countActive(UUID clientId, OffsetDateTime now) {
        return count(select().where("oauth_client_id", clientId).and(WORKS, now));
    }

    @Override
    public Optional<ClientSecretEntity> findActive(String hash, OffsetDateTime now) {
        return first(select().where("secret_hash", hash).and(WORKS, now));
    }

    @Override
    public boolean isActive(UUID id, OffsetDateTime now) {
        return exists(select().where("id", id).and(WORKS, now));
    }

    @Override
    public void recordUse(UUID id, OffsetDateTime at) {
        jdbc.execute(update().set("last_used_at", at).where("id", id).toSql());
    }
}
