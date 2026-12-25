package org.janus.modules.apikey.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.apikey.application.dto.key.ApiKeyColumn;
import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retentions;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.textsOf;

@ApplicationScoped
public class ApiKeyRepositoryJdbc extends GenericJdbcRepository<ApiKeyEntity>
        implements ApiKeyRepository, HasOldRows, HasPersonalData {

    @Inject
    Retentions retentions;

    @Override
    public Page<ApiKeyEntity> findAll(ApiKeyFilterDTO filter) {
        Select select = select(filter)
                .filterEqual("user_id", filter.getUserId())
                .filterText("name", filter.getName(), filter.getNameMatch())
                .filterEqual("key_start", filter.getStart())
                .filterBetween("expires_at", filter.getExpiresAtMin(), filter.getExpiresAtMax())
                .filterBetween("last_used_at", filter.getLastUsedAtMin(), filter.getLastUsedAtMax());
        if (filter.getPermission() != null) {
            select.and("? = ANY (permissions)", filter.getPermission());
        }
        if (Boolean.FALSE.equals(filter.getIncludeExpired())) {
            select.and("expires_at > CURRENT_TIMESTAMP");
        }
        if (filter.getNotUsedSince() != null) {
            select.and("(last_used_at IS NULL OR last_used_at < ?)", filter.getNotUsedSince());
        }
        return page(select, filter, ApiKeyColumn.CREATED_AT);
    }

    @Override
    public List<ApiKeyEntity> findByUserId(UUID userId) {
        return list(select().where("user_id", userId).orderBy("created_at DESC", "id"));
    }

    @Override
    public Optional<ApiKeyEntity> findActive(String hash, OffsetDateTime now) {
        return first(select().where("key_hash", hash).and("expires_at > ?", now));
    }

    @Override
    public void recordUse(UUID id, OffsetDateTime at, @Nullable String address) {
        jdbc.execute(update().set("last_used_at", at).set("last_used_from", address).where("id", id).toSql());
    }

    @Override
    public List<ApiKeyEntity> markExpiring(OffsetDateTime now, Duration ahead) {
        Update mark = update()
                .set("warned_at", now)
                .and("warned_at IS NULL")
                .and("expires_at > ?", now)
                .and("expires_at <= ?", now.plus(ahead))
                .and("expires_at - created_at > CAST(? AS INTERVAL)", ahead.toString())
                .returning("*");
        return jdbc.list(mark.toSql(), this::mapRow);
    }

    @Override
    public long countActive(UUID userId, OffsetDateTime now) {
        return count(select().where("user_id", userId).and("expires_at > ?", now));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName())
                .copying("created_at", "name", "key_start", "permissions", "networks", "expires_at", "last_used_at",
                        "last_used_from", "deleted_at");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(getTableName(), "expires_at", retentions.of(History.ACCESS_RECORDS));
    }

    @Override
    protected String getTableName() {
        return "api_keys";
    }

    @Override
    protected void writeColumns(ApiKeyEntity key, Columns columns) {
        columns.setOnInsert("user_id", key.getUserId())
                .setOnInsert("key_start", key.getStart())
                .setOnInsert("key_hash", key.getHash())
                .setOnInsert("permissions", key.getPermissions().toArray(String[]::new))
                .setOnInsert("networks", key.getNetworks().toArray(String[]::new))
                .setOnInsert("expires_at", key.getExpiresAt())
                .set("name", key.getName())
                .set("last_used_at", key.getLastUsedAt())
                .set("last_used_from", key.getLastUsedFrom());
    }

    @Override
    protected ApiKeyEntity mapRow(ResultSet rs) throws SQLException {
        ApiKeyEntity key = new ApiKeyEntity();
        mapBaseFields(key, rs);
        key.setUserId(rs.getObject("user_id", UUID.class));
        key.setName(rs.getString("name"));
        key.setStart(rs.getString("key_start"));
        key.setHash(rs.getString("key_hash"));
        key.setPermissions(textsOf(rs, "permissions"));
        key.setNetworks(textsOf(rs, "networks"));
        key.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        key.setLastUsedAt(rs.getObject("last_used_at", OffsetDateTime.class));
        key.setLastUsedFrom(rs.getString("last_used_from"));
        return key;
    }
}
