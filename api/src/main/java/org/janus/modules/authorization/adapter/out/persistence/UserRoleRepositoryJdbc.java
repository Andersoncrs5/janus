package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authorization.application.dto.userrole.UserRoleColumn;
import org.janus.modules.authorization.application.dto.userrole.UserRoleFilterDTO;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class UserRoleRepositoryJdbc extends GenericJdbcRepository<UserRoleEntity>
        implements UserRoleRepository, HasPersonalData {

    private static final String NOT_EXPIRED = "expires_at IS NULL OR expires_at > CURRENT_TIMESTAMP";

    @Override
    public Page<UserRoleEntity> findAll(UserRoleFilterDTO filter) {
        Select select = select(filter)
                .filterEqual("user_id", filter.getUserId())
                .filterEqual("role_id", filter.getRoleId())
                .filterEqual("assigned_by", filter.getAssignedById())
                .filterBetween("expires_at", filter.getExpiresAtMin(), filter.getExpiresAtMax());
        if (filter.getIsExpired() != null) {
            select.and(filter.getIsExpired() ? "expires_at <= CURRENT_TIMESTAMP" : NOT_EXPIRED);
        }
        return page(select, filter, UserRoleColumn.CREATED_AT);
    }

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

    private Select link(UUID userId, UUID roleId) {
        return select().where("user_id", userId).where("role_id", roleId);
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(getTableName())
                .withName("roles")
                .copying("created_at AS since", "(SELECT slug FROM roles WHERE id = role_id) AS role", "expires_at",
                        "deleted_at AS until");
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
