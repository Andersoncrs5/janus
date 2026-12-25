package org.janus.modules.device.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.device.application.dto.DeviceColumn;
import org.janus.modules.device.application.dto.DeviceFilterDTO;
import org.janus.modules.device.application.dto.UserDeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retentions;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class DeviceRepositoryJdbc extends GenericJdbcRepository<DeviceEntity>
        implements DeviceRepository, HasOldRows, HasPersonalData {

    private static final String TRUSTED = "trusted_until IS NOT NULL AND trusted_until > CURRENT_TIMESTAMP";

    @Inject
    Retentions retentions;

    @Override
    public Page<DeviceEntity> findAll(UserDeviceFilterDTO filter) {
        return find(filter, filter.getUserId());
    }

    @Override
    public Page<DeviceEntity> findAll(UUID userId, DeviceFilterDTO filter) {
        return find(filter, userId);
    }

    private Page<DeviceEntity> find(DeviceFilterDTO filter, @Nullable UUID userId) {
        Select select = select(filter)
                .filterEqual("user_id", userId)
                .filterText("name", filter.getName(), filter.getNameMatch())
                .filterEqual("platform", filter.getPlatform())
                .filterText("ip_address", filter.getIpAddress(), filter.getIpAddressMatch())
                .filterText("user_agent", filter.getUserAgent(), filter.getUserAgentMatch())
                .filterBetween("last_seen_at", filter.getLastSeenAtMin(), filter.getLastSeenAtMax());
        filterIs(select, TRUSTED, filter.getIsTrusted());
        filterIs(select, "revoked_at IS NOT NULL", filter.getIsRevoked());
        filterIs(select, "suspicious_at IS NOT NULL", filter.getIsSuspicious());
        return page(select, filter, DeviceColumn.CREATED_AT);
    }

    private static void filterIs(Select select, String condition, @Nullable Boolean wanted) {
        if (wanted != null) {
            select.and(wanted ? condition : "NOT (" + condition + ")");
        }
    }

    @Override
    public Optional<DeviceEntity> findOwn(UUID userId, UUID id) {
        return first(own(userId, id));
    }

    @Override
    public Optional<DeviceEntity> findOwnForUpdate(UUID userId, UUID id) {
        return first(own(userId, id).forUpdate());
    }

    private Select own(UUID userId, UUID id) {
        return select().where("user_id", userId).where("id", id);
    }

    @Override
    public Optional<DeviceEntity> findByToken(UUID userId, String tokenHash) {
        return first(withToken(userId, tokenHash));
    }

    @Override
    public Optional<DeviceEntity> findByTokenForUpdate(UUID userId, String tokenHash) {
        return first(withToken(userId, tokenHash).forUpdate());
    }

    private Select withToken(UUID userId, String tokenHash) {
        return select().where("user_id", userId).where("token_hash", tokenHash);
    }

    @Override
    public boolean existsByToken(String tokenHash) {
        return exists(select().where("token_hash", tokenHash));
    }

    @Override
    public void recordUse(UUID id, @Nullable String ipAddress, OffsetDateTime at) {
        jdbc.execute(update()
                .set("last_seen_at", at)
                .set("ip_address", ipAddress)
                .and("id IN (SELECT id FROM devices WHERE id = ? AND last_seen_at < ? FOR UPDATE SKIP LOCKED)", id, at)
                .toSql());
    }

    @Override
    public List<UUID> endTrust(UUID userId, OffsetDateTime now) {
        return jdbc.list(update()
                .set("trusted_until", null)
                .where("user_id", userId)
                .and("trusted_until > ?", now)
                .returning("id")
                .toSql(), rs -> rs.getObject("id", UUID.class));
    }

    @Override
    public void deleteLeastSeen(UUID userId, int kept) {
        jdbc.execute(new Delete(getTableName()).and("""
                id IN (SELECT id FROM devices
                       WHERE user_id = ?
                       ORDER BY last_seen_at DESC, id
                       OFFSET ?)""", userId, kept).toSql());
    }

    @Override
    public void deleteByUserId(UUID userId) {
        jdbc.execute(new Delete(getTableName()).where("user_id", userId).toSql());
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName())
                .copying("created_at", "name", "platform", "ip_address", "user_agent", "last_seen_at",
                        "trusted_until", "revoked_at", "suspicious_at");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(getTableName(), "last_seen_at", retentions.of(History.ACCESS_RECORDS));
    }

    @Override
    protected String getTableName() {
        return "devices";
    }

    @Override
    protected void writeColumns(DeviceEntity device, Columns columns) {
        columns.setOnInsert("user_id", device.getUserId())
                .setOnInsert("token_hash", device.getTokenHash())
                .setOnInsert("platform", device.getPlatform())
                .set("name", device.getName())
                .set("fingerprint_hash", device.getFingerprintHash())
                .set("ip_address", device.getIpAddress())
                .set("user_agent", device.getUserAgent())
                .set("last_seen_at", device.getLastSeenAt())
                .set("trusted_until", device.getTrustedUntil())
                .set("revoked_at", device.getRevokedAt())
                .set("suspicious_at", device.getSuspiciousAt());
    }

    @Override
    protected DeviceEntity mapRow(ResultSet rs) throws SQLException {
        DeviceEntity device = new DeviceEntity();
        mapBaseFields(device, rs);
        device.setUserId(rs.getObject("user_id", UUID.class));
        device.setTokenHash(rs.getString("token_hash"));
        device.setPlatform(EnumValue.of(DevicePlatform.class, rs.getString("platform")));
        device.setName(rs.getString("name"));
        device.setFingerprintHash(rs.getString("fingerprint_hash"));
        device.setIpAddress(rs.getString("ip_address"));
        device.setUserAgent(rs.getString("user_agent"));
        device.setLastSeenAt(rs.getObject("last_seen_at", OffsetDateTime.class));
        device.setTrustedUntil(rs.getObject("trusted_until", OffsetDateTime.class));
        device.setRevokedAt(rs.getObject("revoked_at", OffsetDateTime.class));
        device.setSuspiciousAt(rs.getObject("suspicious_at", OffsetDateTime.class));
        return device;
    }
}
