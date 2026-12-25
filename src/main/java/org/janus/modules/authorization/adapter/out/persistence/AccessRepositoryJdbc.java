package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.access.AssignedRole;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.GrantedPermission;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AccessRepositoryJdbc implements AccessRepository {

    private final JdbcExecutor jdbc;

    @Override
    public Set<String> findRoles(UUID userId) {
        return slugsOf(rolesOf(userId));
    }

    @Override
    public Set<String> findOwnRoles(UUID userId) {
        return slugsOf(ownRolesOf(userId));
    }

    private Set<String> slugsOf(Select roles) {
        return Set.copyOf(jdbc.list(roles.columns("DISTINCT r.slug").toSql(), rs -> rs.getString("slug")));
    }

    @Override
    public List<UUID> findUsersWith(String role) {
        return jdbc.list(rolesInForce().columns("DISTINCT ur.user_id").where("r.slug", role).toSql(),
                rs -> rs.getObject("user_id", UUID.class));
    }

    @Override
    public List<UUID> findUsersGranted(String permission) {
        Select users = grantsOf(rolesInForce())
                .columns("DISTINCT ur.user_id")
                .where("p.slug", permission)
                .and("rp.effect = 'allow'");
        return jdbc.list(users.toSql(), rs -> rs.getObject("user_id", UUID.class));
    }

    @Override
    public List<Grant> findGrants(UUID userId) {
        return grantsIn(rolesOf(userId));
    }

    @Override
    public List<Grant> findOwnGrants(UUID userId) {
        return grantsIn(ownRolesOf(userId));
    }

    private List<Grant> grantsIn(Select roles) {
        Select grants = grantsOf(roles)
                .columns("r.slug AS role, p.slug AS permission, rp.effect, rp.conditions");
        return jdbc.list(grants.toSql(), rs -> new Grant(
                rs.getString("role"),
                rs.getString("permission"),
                EnumValue.of(PermissionEffectEnum.class, rs.getString("effect")),
                rs.getString("conditions")));
    }

    @Override
    public Set<String> findPermissionsOfRole(UUID roleId) {
        Select grants = grantsOf(new Select("roles r").where("r.id", roleId))
                .columns("p.slug")
                .and("rp.effect = 'allow'");
        return Set.copyOf(jdbc.list(grants.toSql(), rs -> rs.getString("slug")));
    }

    @Override
    public List<AssignedRole> findAssignedRoles(UUID userId) {
        Select roles = rolesIn("user_roles ur").and("ur.deleted_at IS NULL")
                .columns("r.id, r.slug, ur.expires_at")
                .where("ur.user_id", userId)
                .orderBy("r.slug");
        return jdbc.list(roles.toSql(), rs -> new AssignedRole(
                rs.getObject("id", UUID.class),
                rs.getString("slug"),
                rs.getObject("expires_at", OffsetDateTime.class)));
    }

    @Override
    public List<UUID> findUsersWithRoles(@Nullable UUID last, int limit) {
        return idsAfter("user_id", "user_roles", last, limit);
    }

    @Override
    public List<UUID> findRolesWithPermissions(@Nullable UUID last, int limit) {
        return idsAfter("role_id", "role_permissions", last, limit);
    }

    private List<UUID> idsAfter(String column, String table, @Nullable UUID last, int limit) {
        Select ids = new Select(table).columns("DISTINCT " + column).and("deleted_at IS NULL")
                .orderBy(column).limit(limit);
        if (last != null) {
            ids.and(column + " > ?", last);
        }
        return jdbc.list(ids.toSql(), rs -> rs.getObject(column, UUID.class));
    }

    @Override
    public List<GrantedPermission> findGrantedPermissions(UUID roleId) {
        Select permissions = permissionsOf(new Select("roles r").where("r.id", roleId).and("r.deleted_at IS NULL"))
                .columns("p.id, p.slug, rp.effect, rp.conditions, rp.expires_at")
                .orderBy("p.slug");
        return jdbc.list(permissions.toSql(), rs -> new GrantedPermission(
                rs.getObject("id", UUID.class),
                rs.getString("slug"),
                EnumValue.of(PermissionEffectEnum.class, rs.getString("effect")),
                rs.getString("conditions"),
                rs.getObject("expires_at", OffsetDateTime.class)));
    }

    private static Select rolesOf(UUID userId) {
        return rolesInForce().where("ur.user_id", userId);
    }

    private static Select ownRolesOf(UUID userId) {
        return rolesOf(userId).and("NOT ur.is_provisioned");
    }

    /**
     * It does not matter whether somebody gave the role to the user or to a group where the user is.
     */
    private static Select rolesInForce() {
        return rolesIn("held_roles ur").and("r.is_active");
    }

    private static Select rolesIn(String assignments) {
        return new Select(assignments)
                .join("roles r ON r.id = ur.role_id")
                .and("r.deleted_at IS NULL")
                .and("ur.expires_at IS NULL OR ur.expires_at > CURRENT_TIMESTAMP");
    }

    private static Select grantsOf(Select roles) {
        return permissionsOf(roles).and("p.is_active");
    }

    private static Select permissionsOf(Select roles) {
        return roles
                .join("role_permissions rp ON rp.role_id = r.id")
                .join("permissions p ON p.id = rp.permission_id")
                .and("rp.deleted_at IS NULL AND p.deleted_at IS NULL")
                .and("rp.expires_at IS NULL OR rp.expires_at > CURRENT_TIMESTAMP");
    }
}
