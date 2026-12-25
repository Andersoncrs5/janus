package org.janus.modules.identity.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.identity.application.dto.user.UserColumn;
import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.out.UserRepository;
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

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
public class UserRepositoryJdbc extends GenericJdbcRepository<UserEntity>
        implements UserRepository, HasOldRows, HasPersonalData {

    @Inject
    Retentions retentions;

    @Override
    public Page<UserEntity> findAll(UserFilterDTO filter) {
        Select select = select(filter)
                .filterText("email", filter.getEmail(), filter.getEmailMatch())
                .filterText("username", filter.getUsername(), filter.getUsernameMatch())
                .filterText("full_name", filter.getFullName(), filter.getFullNameMatch())
                .filterEqual("is_email_verified", filter.getIsEmailVerified())
                .filterEqual("is_active", filter.getIsActive())
                .filterBetween("last_login_at", filter.getLastLoginAtMin(), filter.getLastLoginAtMax());
        return page(select, filter, UserColumn.CREATED_AT);
    }

    @Override
    public Optional<UserEntity> findByEmail(String email) {
        return first(select().whereIgnoreCase("email", email));
    }

    @Override
    public boolean recordLogin(UUID id, OffsetDateTime at) {
        return execute(update().set("last_login_at", at).where("id", id).where("is_active", true)) > 0;
    }

    @Override
    public List<UUID> findWaitingForErasure(OffsetDateTime deletedBefore, int limit) {
        Select ids = new Select(getTableName())
                .columns("id")
                .and("erased_at IS NULL")
                .and("deleted_at <= ?", deletedBefore)
                .orderBy("deleted_at")
                .limit(limit);
        return jdbc.list(ids.toSql(), rs -> rs.getObject("id", UUID.class));
    }

    @Override
    public boolean isWaitingForErasure(UUID id) {
        return first(new Select(getTableName())
                .where("id", id)
                .and("deleted_at IS NOT NULL")
                .and("erased_at IS NULL")
                .forUpdate()).isPresent();
    }

    /**
     * What is left of an erased user stays for as long as the access records that belong to it.
     */
    @Override
    public OldRows oldRows() {
        return new OldRows(getTableName(), "erased_at", retentions.of(History.ACCESS_RECORDS));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.changed(getTableName(), """
                        email = 'erased-' || id || '@erased.invalid', username = NULL, full_name = NULL,
                        is_email_verified = FALSE, last_login_at = NULL, version = version + 1,
                        updated_at = CURRENT_TIMESTAMP, erased_at = CURRENT_TIMESTAMP""")
                .withName("account")
                .withWhose("id = me")
                .copying("created_at", "email", "is_email_verified", "username", "full_name", "is_active",
                        "last_login_at", "updated_at", "deleted_at");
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
        user.setLastLoginAt(rs.getObject("last_login_at", OffsetDateTime.class));
        return user;
    }
}
