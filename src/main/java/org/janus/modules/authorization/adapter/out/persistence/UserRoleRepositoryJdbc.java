package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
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
@RequiredArgsConstructor
public class UserRoleRepositoryJdbc extends GenericJdbcRepository<UserRoleEntity> implements UserRoleRepository {

    private static final String NOT_EXPIRED = "expires_at IS NULL OR expires_at > CURRENT_TIMESTAMP";

    private final RoleRepositoryJdbc roles;

    @Override
    public Optional<UserRoleEntity> findByUserIdAndRoleId(UUID userId, UUID roleId) {
        return first(link(userId, roleId));
    }

    @Override
    public boolean existsByUserIdAndRoleId(UUID userId, UUID roleId) {
        return exists(link(userId, roleId));
    }

    @Override
    public boolean existsActiveByUserIdAndRoleId(UUID userId, UUID roleId) {
        return exists(link(userId, roleId).and(NOT_EXPIRED));
    }

    @Override
    public List<UUID> findAllRoleIdsByUserId(UUID userId) {
        return jdbc.list(select().where("user_id", userId).toSql(), rs -> rs.getObject("role_id", UUID.class));
    }

    @Override
    public List<String> findRolesOnlyNameByUserId(UUID userId) {
        return jdbc.list(activeRoles().columns("r.name").where("ur.user_id", userId).toSql(),
                rs -> rs.getString("name"));
    }

    @Override
    public List<RoleEntity> findRolesByUserId(UUID userId) {
        return jdbc.list(activeRoles().columns("r.*").where("ur.user_id", userId).toSql(), roles::mapRow);
    }

    @Override
    public Optional<String> findRoleNameById(UUID id) {
        return jdbc.first(rolesOfUsers().columns("r.name").where("ur.id", id).toSql(), rs -> rs.getString("name"));
    }

    @Override
    public int deleteByUserIdAndRoleId(UUID userId, UUID roleId) {
        return jdbc.execute(new Delete(getTableName())
                .where("user_id", userId)
                .where("role_id", roleId)
                .toSql());
    }

    @Override
    public int deleteAllByUserId(UUID userId) {
        return jdbc.execute(new Delete(getTableName()).where("user_id", userId).toSql());
    }

    private Select link(UUID userId, UUID roleId) {
        return select().where("user_id", userId).where("role_id", roleId);
    }

    private static Select rolesOfUsers() {
        return new Select("user_roles ur")
                .join("roles r ON r.id = ur.role_id")
                .and("ur.deleted_at IS NULL AND r.deleted_at IS NULL");
    }

    private static Select activeRoles() {
        return rolesOfUsers()
                .and("r.is_active")
                .and("ur.expires_at IS NULL OR ur.expires_at > CURRENT_TIMESTAMP");
    }

    @Override
    protected String getTableName() {
        return UserRoleEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(UserRoleEntity userRole, Columns columns) {
        columns.set("user_id", userRole.getUserId())
                .set("role_id", userRole.getRoleId())
                .set("expires_at", userRole.getExpiresAt())
                .set("assigned_by", userRole.getAssignedById());
    }

    @Override
    protected UserRoleEntity mapRow(ResultSet rs) throws SQLException {
        UserRoleEntity userRole = new UserRoleEntity();
        mapBaseFields(userRole, rs);
        userRole.setUserId(rs.getObject("user_id", UUID.class));
        userRole.setRoleId(rs.getObject("role_id", UUID.class));
        userRole.setExpiresAt(rs.getObject("expires_at", OffsetDateTime.class));
        userRole.setAssignedById(rs.getObject("assigned_by", UUID.class));
        return userRole;
    }
}
