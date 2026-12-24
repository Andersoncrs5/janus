package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AccessRepositoryJdbc implements AccessRepository {

    private final JdbcExecutor jdbc;

    @Override
    public Set<String> findRoles(UUID userId) {
        return Set.copyOf(jdbc.list(rolesOf(userId).columns("DISTINCT r.slug").toSql(), rs -> rs.getString("slug")));
    }

    @Override
    public List<UUID> findUsersWith(String role) {
        return jdbc.list(rolesInForce().columns("ur.user_id").where("r.slug", role).toSql(),
                rs -> rs.getObject("user_id", UUID.class));
    }

    @Override
    public List<Grant> findGrants(UUID userId) {
        Select grants = grantsOf(rolesOf(userId))
                .columns("r.slug AS role, p.slug AS permission, rp.effect, rp.conditions");
        return jdbc.list(grants.toSql(), rs -> new Grant(
                rs.getString("role"),
                rs.getString("permission"),
                PermissionEffectEnum.valueOf(rs.getString("effect")),
                rs.getString("conditions")));
    }

    @Override
    public Set<String> findPermissionsOfRole(UUID roleId) {
        Select grants = grantsOf(new Select("roles r").where("r.id", roleId))
                .columns("p.slug")
                .and("rp.effect = 'ALLOW'");
        return Set.copyOf(jdbc.list(grants.toSql(), rs -> rs.getString("slug")));
    }

    private static Select rolesOf(UUID userId) {
        return rolesInForce().where("ur.user_id", userId);
    }

    private static Select rolesInForce() {
        return new Select("user_roles ur")
                .join("roles r ON r.id = ur.role_id")
                .and("ur.deleted_at IS NULL AND r.deleted_at IS NULL AND r.is_active")
                .and("ur.expires_at IS NULL OR ur.expires_at > CURRENT_TIMESTAMP");
    }

    private static Select grantsOf(Select roles) {
        return roles
                .join("role_permissions rp ON rp.role_id = r.id")
                .join("permissions p ON p.id = rp.permission_id")
                .and("rp.deleted_at IS NULL AND p.deleted_at IS NULL AND p.is_active")
                .and("rp.expires_at IS NULL OR rp.expires_at > CURRENT_TIMESTAMP");
    }
}
