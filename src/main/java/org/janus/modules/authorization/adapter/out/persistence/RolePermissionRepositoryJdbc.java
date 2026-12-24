package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;
import static java.util.Objects.requireNonNullElseGet;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumsOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.jsonb;

@ApplicationScoped
public class RolePermissionRepositoryJdbc extends GenericJdbcRepository<RolePermissionEntity> implements RolePermissionRepository {

    private static final String EFFECT = "permission_effect_enum";
    private static final String NOT_EXPIRED = "expires_at IS NULL OR expires_at > ?";

    @Override
    public Page<RolePermissionEntity> findAll(RolePermissionFilterDTO filter) {
        Select select = select(filter)
                .filterEqual("role_id", filter.getRoleId())
                .filterEqual("permission_id", filter.getPermissionId())
                .filterEqual("assigned_by", filter.getAssignedBy())
                .filterIn("effect", enumsOf(EFFECT, filter.getEffect()))
                .filterFrom("expires_at", filter.getExpiresAtFrom())
                .filterTo("expires_at", filter.getExpiresAtTo());
        if (filter.getIsExpired() != null) {
            select.and(filter.getIsExpired() ? "expires_at <= ?" : NOT_EXPIRED, OffsetDateTime.now());
        }
        return page(select, filter, filter.getOrders());
    }

    @Override
    public Optional<RolePermissionEntity> findByRoleIdAndPermissionId(UUID roleId, UUID permissionId) {
        return first(select().where("role_id", roleId).where("permission_id", permissionId));
    }

    @Override
    public boolean existsByRoleIdAndPermissionId(UUID roleId, UUID permissionId) {
        return exists(select().where("role_id", roleId).where("permission_id", permissionId));
    }

    @Override
    public List<RolePermissionEntity> findAllByRoleId(UUID roleId) {
        return list(select().where("role_id", roleId));
    }

    @Override
    public List<RolePermissionEntity> findAllActiveByRoleId(UUID roleId, OffsetDateTime now) {
        return list(select()
                .where("role_id", roleId)
                .and(NOT_EXPIRED, requireNonNullElseGet(now, OffsetDateTime::now)));
    }

    @Override
    public List<RolePermissionEntity> findAllByPermissionId(UUID permissionId) {
        return list(select().where("permission_id", permissionId));
    }

    @Override
    public long countByRoleId(UUID roleId) {
        return count(select().where("role_id", roleId));
    }

    @Override
    public Set<UUID> findPermissionIdsWithRevoked(UUID roleId) {
        SqlStatement statement = new Select(getTableName()).columns("DISTINCT permission_id").where("role_id", roleId).toSql();
        return new HashSet<>(jdbc.list(statement, rs -> rs.getObject("permission_id", UUID.class)));
    }

    @Override
    protected String getTableName() {
        return RolePermissionEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(RolePermissionEntity grant, Columns columns) {
        columns.set("role_id", grant.getRoleId())
                .set("permission_id", grant.getPermissionId())
                .set("effect", enumOf(EFFECT, requireNonNullElse(grant.getEffect(), PermissionEffectEnum.ALLOW)))
                .set("conditions", jsonb(grant.getConditions()))
                .set("expires_at", grant.getExpiresAt())
                .set("assigned_by", grant.getAssignedBy())
                .set("assigned_at", requireNonNullElseGet(grant.getAssignedAt(), OffsetDateTime::now));
    }

    @Override
    protected RolePermissionEntity mapRow(ResultSet rs) throws SQLException {
        RolePermissionEntity grant = new RolePermissionEntity();
        mapBaseFields(grant, rs);
        grant.setRoleId(rs.getObject("role_id", UUID.class));
        grant.setPermissionId(rs.getObject("permission_id", UUID.class));
        grant.setEffect(PermissionEffectEnum.valueOf(rs.getString("effect")));
        grant.setConditions(rs.getString("conditions"));
        grant.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        grant.setAssignedBy(rs.getObject("assigned_by", UUID.class));
        grant.setAssignedAt(rs.getObject("assigned_at", OffsetDateTime.class));
        return grant;
    }
}
