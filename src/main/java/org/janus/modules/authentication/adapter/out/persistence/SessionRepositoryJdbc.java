package org.janus.modules.authentication.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.session.SessionColumn;
import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.client.ClientInfo;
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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumsIn;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.valuesOf;

@ApplicationScoped
public class SessionRepositoryJdbc extends GenericJdbcRepository<SessionEntity>

        implements SessionRepository, HasOldRows, HasPersonalData {

    @Inject
    Retentions retentions;

    @Override
    public Page<SessionEntity> findAll(SessionFilterDTO filter) {
        Select select = select(filter)
                .filterEqual("user_id", filter.getUserId())
                .filterText("ip_address", filter.getIpAddress(), filter.getIpAddressMatch())
                .filterText("user_agent", filter.getUserAgent(), filter.getUserAgentMatch())
                .filterEqual("operator_id", filter.getOperatorId())
                .filterEqual("device_id", filter.getDeviceId())
                .filterEqual("is_revoked", filter.getIsRevoked())
                .filterBetween("expires_at", filter.getExpiresAtMin(), filter.getExpiresAtMax())
                .filterBetween("last_used_at", filter.getLastUsedAtMin(), filter.getLastUsedAtMax());
        if (Boolean.FALSE.equals(filter.getIncludeExpired())) {
            select.and("expires_at > CURRENT_TIMESTAMP");
        }
        return page(select, filter, SessionColumn.CREATED_AT);
    }

    @Override
    public Optional<SessionEntity> findActive(UUID id, UUID userId, OffsetDateTime now) {
        return first(select()
                .where("id", id)
                .where("user_id", userId)
                .where("is_revoked", false)
                .and("expires_at > ?", now));
    }

    @Override
    public Optional<SessionEntity> findActiveById(UUID id, OffsetDateTime now, OffsetDateTime usedSince) {
        return first(active(now, usedSince).where("id", id));
    }

    @Override
    public Optional<SessionEntity> authenticate(UUID id, Authentication authentication) {
        Update authenticate = update()
                .set("authenticated_at", authentication.at())
                .set("authentication_methods", valuesOf(authentication.methods()))
                .where("id", id)
                .where("is_revoked", false)
                .returning("*");
        return jdbc.first(authenticate.toSql(), this::mapRow);
    }

    @Override
    public Optional<SessionEntity> renew(UUID id, ClientInfo client, OffsetDateTime now, OffsetDateTime usedSince) {
        Update renew = update()
                .set("last_used_at", now)
                .set("ip_address", client.ipAddress())
                .set("user_agent", client.userAgent())
                .where("id", id)
                .where("is_revoked", false)
                .and("expires_at > ?", now)
                .and("last_used_at > ?", usedSince)
                .returning("*");
        return jdbc.first(renew.toSql(), this::mapRow);
    }

    @Override
    public void use(UUID id, OffsetDateTime now) {
        jdbc.execute(update()
                .set("last_used_at", now)
                .where("id", id)
                .where("is_revoked", false)
                .and("last_used_at < ?", now)
                .toSql());
    }

    @Override
    public List<SessionEntity> findActiveByUserId(UUID userId, OffsetDateTime now, OffsetDateTime usedSince) {
        return list(active(now, usedSince).where("user_id", userId).orderBy("last_used_at DESC"));
    }

    @Override
    public List<ClientInfo> findPlaces(UUID userId, OffsetDateTime usedSince) {
        Select places = select().columns("DISTINCT ip_address, user_agent")
                .where("user_id", userId)
                .and("operator_id IS NULL")
                .and("last_used_at > ?", usedSince);
        return jdbc.list(places.toSql(), rs -> new ClientInfo(rs.getString("ip_address"), rs.getString("user_agent")));
    }

    private Select active(OffsetDateTime now, OffsetDateTime usedSince) {
        return select()
                .where("is_revoked", false)
                .and("expires_at > ?", now)
                .and("last_used_at > ?", usedSince);
    }

    @Override
    public List<UUID> revoke(UUID id, UUID userId) {
        return idsOf(revoke().where("id", id).where("user_id", userId));
    }

    @Override
    public List<UUID> revokeOthers(UUID userId, UUID keptId) {
        return idsOf(revoke().where("user_id", userId).and("id <> ?", keptId));
    }

    @Override
    public List<UUID> revokeAllByUserId(UUID userId) {
        return idsOf(revoke().where("user_id", userId));
    }

    @Override
    public List<UUID> revokeAllByDeviceId(UUID deviceId) {
        return idsOf(revoke().where("device_id", deviceId));
    }

    @Override
    public List<UUID> revokeLeastUsed(UUID userId, int kept, OffsetDateTime now) {
        return idsOf(revoke().and("""
                id IN (SELECT id FROM sessions
                       WHERE user_id = ? AND operator_id IS NULL AND NOT is_revoked AND expires_at > ?
                       ORDER BY last_used_at DESC, id
                       OFFSET ?)""", userId, now, kept));
    }

    @Override
    public List<SessionEntity> revokeAllByOperatorId(UUID operatorId) {
        return jdbc.list(revoke().where("operator_id", operatorId).returning("*").toSql(), this::mapRow);
    }

    private Update revoke() {
        return update().set("is_revoked", true).where("is_revoked", false);
    }

    private List<UUID> idsOf(Update update) {
        return jdbc.list(update.returning("id").toSql(), rs -> rs.getObject("id", UUID.class));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.kept(getTableName(), "Who logged in, when and from where: KEEP_ACCESS_RECORDS_FOR")
                .copying("created_at",
                        "CASE WHEN operator_id IS NULL THEN ip_address END AS ip_address",
                        "CASE WHEN operator_id IS NULL THEN user_agent END AS user_agent",
                        "operator_id IS NOT NULL AS by_operator", "operator_reason", "authentication_methods",
                        "last_used_at", "expires_at", "is_revoked AS is_over");
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(getTableName(), "expires_at", retentions.of(History.ACCESS_RECORDS));
    }

    @Override
    protected String getTableName() {
        return "sessions";
    }

    @Override
    protected void writeColumns(SessionEntity session, Columns columns) {
        columns.setOnInsert("user_id", session.getUserId())
                .setOnInsert("operator_id", session.getOperatorId())
                .setOnInsert("operator_reason", session.getOperatorReason())
                .setOnInsert("device_id", session.getDeviceId())
                .set("ip_address", session.getIpAddress())
                .set("user_agent", session.getUserAgent())
                .set("authenticated_at", session.getAuthentication().at())
                .set("authentication_methods", valuesOf(session.getAuthentication().methods()))
                .set("is_revoked", requireNonNullElse(session.getIsRevoked(), false))
                .set("expires_at", session.getExpiresAt())
                .set("last_used_at", session.getLastUsedAt());
    }

    @Override
    protected SessionEntity mapRow(ResultSet rs) throws SQLException {
        SessionEntity session = new SessionEntity();
        mapBaseFields(session, rs);
        session.setUserId(rs.getObject("user_id", UUID.class));
        session.setOperatorId(rs.getObject("operator_id", UUID.class));
        session.setOperatorReason(rs.getString("operator_reason"));
        session.setDeviceId(rs.getObject("device_id", UUID.class));
        session.setIpAddress(rs.getString("ip_address"));
        session.setUserAgent(rs.getString("user_agent"));
        session.setAuthentication(new Authentication(
                rs.getObject("authenticated_at", OffsetDateTime.class),
                enumsIn(rs, "authentication_methods", AuthenticationMethod.class)));
        session.setIsRevoked(rs.getBoolean("is_revoked"));
        session.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        session.setLastUsedAt(rs.getObject("last_used_at", OffsetDateTime.class));
        return session;
    }
}
