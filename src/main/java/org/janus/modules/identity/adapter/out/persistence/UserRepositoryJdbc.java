package org.janus.modules.identity.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
public class UserRepositoryJdbc extends GenericJdbcRepository<UserEntity> implements UserRepository {

    @Override
    public Page<UserEntity> findAll(UserFilterDTO filter) {
        return page(
                select(filter)
                        .filterContains("email", filter.getEmail())
                        .filterContains("username", filter.getUsername())
                        .filterContains("full_name", filter.getFullName())
                        .filterEqual("is_email_verified", filter.getIsEmailVerified())
                        .filterEqual("is_active", filter.getIsActive())
                        .filterFrom("last_login_at", filter.getLastLoginAtFrom())
                        .filterTo("last_login_at", filter.getLastLoginAtTo()),
                filter,
                filter.getOrders());
    }

    @Override
    public Optional<UserEntity> findByEmail(String email) {
        return first(select().whereIgnoreCase("email", email));
    }

    @Override
    public boolean existsByEmail(String email) {
        return exists(select().whereIgnoreCase("email", email));
    }

    @Override
    public Optional<UserEntity> findByUsername(String username) {
        return first(select().whereIgnoreCase("username", username));
    }

    @Override
    public boolean existsByUsername(String username) {
        return exists(select().whereIgnoreCase("username", username));
    }

    @Override
    protected String getTableName() {
        return UserEntity.TABLE_NAME;
    }

    @Override
    protected void writeColumns(UserEntity user, Columns columns) {
        columns.set("email", user.getEmail())
                .set("username", user.getUsername())
                .set("full_name", user.getFullName())
                .set("is_active", requireNonNullElse(user.getIsActive(), false))
                .set("is_email_verified", requireNonNullElse(user.getIsEmailVerified(), false))
                .set("failed_login_attempts", requireNonNullElse(user.getFailedLoginAttempts(), 0))
                .set("locked_until", user.getLockedUntil())
                .set("last_login_at", user.getLastLoginAt());
    }

    @Override
    protected UserEntity mapRow(ResultSet rs) throws SQLException {
        UserEntity user = new UserEntity();
        mapBaseFields(user, rs);
        user.setEmail(rs.getString("email"));
        user.setUsername(rs.getString("username"));
        user.setFullName(rs.getString("full_name"));
        user.setIsActive(rs.getBoolean("is_active"));
        user.setIsEmailVerified(rs.getBoolean("is_email_verified"));
        user.setFailedLoginAttempts(rs.getInt("failed_login_attempts"));
        user.setLockedUntil(rs.getObject("locked_until", OffsetDateTime.class));
        user.setLastLoginAt(rs.getObject("last_login_at", OffsetDateTime.class));
        return user;
    }
}
