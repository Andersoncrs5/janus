package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionModule;
import org.janus.shared.domain.enums.permission.PermissionResource;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumsOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.jsonb;

@ApplicationScoped
public class PermissionRepositoryJdbc extends GenericJdbcRepository<PermissionEntity> implements PermissionRepository {

    private static final String MODULE = "permission_module";
    private static final String RESOURCE = "permission_resource";
    private static final String RISK_LEVEL = "permission_risk_level";

    @Override
    public Page<PermissionEntity> findAll(PermissionFilterDTO filter) {
        return page(
                select(filter)
                        .filterContains("name", filter.getName())
                        .filterContains("slug", filter.getSlug())
                        .filterContains("action", filter.getAction())
                        .filterIn("module", enumsOf(MODULE, filter.getModule()))
                        .filterIn("resource", enumsOf(RESOURCE, filter.getResource()))
                        .filterIn("risk_level", enumsOf(RISK_LEVEL, filter.getRiskLevel()))
                        .filterEqual("is_active", filter.getIsActive())
                        .filterEqual("is_system", filter.getIsSystem())
                        .filterEqual("created_by", filter.getCreatedBy()),
                filter,
                filter.getOrders());
    }

    @Override
    public Optional<PermissionEntity> findByName(String name) {
        return first(select().where("name", name));
    }

    @Override
    public boolean existsByName(String name) {
        return exists(select().where("name", name));
    }

    @Override
    public boolean existsBySlug(String slug) {
        return exists(select().where("slug", slug));
    }

    @Override
    public List<String> findPermissionSlugsByRoleName(String roleName) {
        return roleName == null ? List.of() : findPermissionSlugsByRoleNames(List.of(roleName));
    }

    @Override
    public List<String> findPermissionSlugsByRoleNames(List<String> roleNames) {
        return roleNames == null ? List.of() : slugs(grantedPermissions().whereIn("r.name", roleNames));
    }

    @Override
    public List<String> findPermissionSlugsByRoleId(UUID roleId) {
        return roleId == null ? List.of() : findPermissionSlugsByRoleIds(List.of(roleId));
    }

    @Override
    public List<String> findPermissionSlugsByRoleIds(List<UUID> roleIds) {
        return roleIds == null ? List.of() : slugs(grantedPermissions().whereIn("r.id", roleIds));
    }

    private Select grantedPermissions() {
        return new Select("permissions p")
                .columns("DISTINCT p.slug")
                .join("role_permissions rp ON rp.permission_id = p.id")
                .join("roles r ON r.id = rp.role_id")
                .and("r.is_active AND r.deleted_at IS NULL")
                .and("p.is_active AND p.deleted_at IS NULL")
                .and("rp.deleted_at IS NULL")
                .and("rp.expires_at IS NULL OR rp.expires_at > CURRENT_TIMESTAMP");
    }

    private List<String> slugs(Select select) {
        return jdbc.list(select.toSql(), rs -> rs.getString("slug"));
    }

    @Override
    protected String getTableName() {
        return "permissions";
    }

    @Override
    protected void writeColumns(PermissionEntity permission, Columns columns) {
        columns.set("name", permission.getName())
                .set("slug", permission.getSlug())
                .set("description", permission.getDescription())
                .set("module", enumOf(MODULE, permission.getModule()))
                .set("resource", enumOf(RESOURCE, permission.getResource()))
                .set("action", permission.getAction())
                .set("risk_level", enumOf(RISK_LEVEL,
                        requireNonNullElse(permission.getRiskLevel(), PermissionRiskLevel.LOW)))
                .set("is_active", requireNonNullElse(permission.getIsActive(), true))
                .set("is_system", requireNonNullElse(permission.getIsSystem(), false))
                .set("metadata", jsonb(permission.getMetadata()))
                .setOnInsert("created_by", permission.getCreatedBy());
    }

    @Override
    protected PermissionEntity mapRow(ResultSet rs) throws SQLException {
        PermissionEntity permission = new PermissionEntity();
        mapBaseFields(permission, rs);
        permission.setName(rs.getString("name"));
        permission.setSlug(rs.getString("slug"));
        permission.setDescription(rs.getString("description"));
        permission.setModule(PermissionModule.valueOf(rs.getString("module")));
        permission.setResource(PermissionResource.valueOf(rs.getString("resource")));
        permission.setAction(rs.getString("action"));
        permission.setRiskLevel(PermissionRiskLevel.valueOf(rs.getString("risk_level")));
        permission.setIsActive(rs.getBoolean("is_active"));
        permission.setIsSystem(rs.getBoolean("is_system"));
        permission.setMetadata(rs.getString("metadata"));
        permission.setCreatedBy(rs.getObject("created_by", UUID.class));
        return permission;
    }
}
