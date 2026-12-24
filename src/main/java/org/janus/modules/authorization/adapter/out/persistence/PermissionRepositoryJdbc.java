package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.permission.PermissionPart;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.enumsOf;
import static org.janus.shared.infrastructure.persistence.jdbc.PostgresValues.jsonb;

@ApplicationScoped
public class PermissionRepositoryJdbc extends GenericJdbcRepository<PermissionEntity> implements PermissionRepository {

    private static final String RISK_LEVEL = "permission_risk_level";

    @Override
    public Page<PermissionEntity> findAll(PermissionFilterDTO filter) {
        return page(
                select(filter)
                        .filterContains("name", filter.getName())
                        .filterContains("slug", filter.getSlug())
                        .filterContains("action", filter.getAction())
                        .filterIn("module", normalized(filter.getModule()))
                        .filterIn("resource", normalized(filter.getResource()))
                        .filterIn("risk_level", enumsOf(RISK_LEVEL, filter.getRiskLevel()))
                        .filterEqual("is_active", filter.getIsActive())
                        .filterEqual("is_system", filter.getIsSystem())
                        .filterEqual("created_by", filter.getCreatedBy()),
                filter,
                filter.getOrders());
    }

    @Nullable
    private static List<String> normalized(@Nullable Set<String> names) {
        return names == null ? null : names.stream().map(PermissionPart::normalize).toList();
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
    protected String getTableName() {
        return "permissions";
    }

    @Override
    protected void writeColumns(PermissionEntity permission, Columns columns) {
        columns.set("name", permission.getName())
                .set("slug", permission.getSlug())
                .set("description", permission.getDescription())
                .set("module", permission.getModule())
                .set("resource", permission.getResource())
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
        permission.setModule(rs.getString("module"));
        permission.setResource(rs.getString("resource"));
        permission.setAction(rs.getString("action"));
        permission.setRiskLevel(PermissionRiskLevel.valueOf(rs.getString("risk_level")));
        permission.setIsActive(rs.getBoolean("is_active"));
        permission.setIsSystem(rs.getBoolean("is_system"));
        permission.setMetadata(rs.getString("metadata"));
        permission.setCreatedBy(rs.getObject("created_by", UUID.class));
        return permission;
    }

    @Override
    public Set<String> findActiveSlugs(Set<String> slugs) {
        Select active = select().columns("slug").whereIn("slug", slugs).where("is_active", true);
        return Set.copyOf(jdbc.list(active.toSql(), rs -> rs.getString("slug")));
    }
}
