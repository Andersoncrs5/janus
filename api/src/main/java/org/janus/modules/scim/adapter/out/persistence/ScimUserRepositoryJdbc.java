package org.janus.modules.scim.adapter.out.persistence;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ProvisionedUser;
import org.janus.modules.scim.domain.resource.ProvisionedUser.GroupOfUser;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.domain.resource.UserProfile;
import org.janus.modules.scim.port.out.ScimUserRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ScimUserRepositoryJdbc implements ScimUserRepository, HasPersonalData {

    private static final String TABLE = "scim_users";

    private final JdbcExecutor jdbc;
    private final ResourceQuery resources;

    @Override
    public Optional<Found<ProvisionedUser>> findAll(ResourceSearch search, boolean withGroups) {
        return resources.find(search, ResourceColumns.USERS, ScimUserRepositoryJdbc::mapRow)
                .map(found -> withGroups ? withGroups(found) : found);
    }

    private Found<ProvisionedUser> withGroups(Found<ProvisionedUser> found) {
        Map<UUID, List<GroupOfUser>> groups =
                groupsOf(found.items().stream().map(ProvisionedUser::id).toList());
        return found.map(user -> user.withGroups(groups.getOrDefault(user.id(), List.of())));
    }

    private Map<UUID, List<GroupOfUser>> groupsOf(List<UUID> userIds) {
        Map<UUID, List<GroupOfUser>> groups = new HashMap<>();
        Select memberships = new Select("group_members m")
                .join("scim_group_resources g ON g.id = m.group_id")
                .columns("m.user_id, g.id, g.name")
                .whereIn("m.user_id", userIds)
                .orderBy("g.name");
        jdbc.list(memberships.toSql(), rs -> groups
                .computeIfAbsent(rs.getObject("user_id", UUID.class), user -> new ArrayList<>())
                .add(new GroupOfUser(rs.getObject("id", UUID.class), rs.getString("name"))));
        return groups;
    }

    @Override
    public Optional<ProvisionedUser> findById(UUID id, boolean withGroups) {
        return jdbc.first(new Select(ResourceColumns.USERS.view()).where("id", id).toSql(),
                        ScimUserRepositoryJdbc::mapRow)
                .map(user -> withGroups ? user.withGroups(groupsOf(List.of(id)).getOrDefault(id, List.of())) : user);
    }

    /**
     * The account is what everybody else locks too. What is in the view is only the same as before once it is ours.
     */
    @Override
    public Optional<ProvisionedUser> findByIdForUpdate(UUID id) {
        return jdbc.first(new Select("users").columns("id").where("id", id).notDeleted().forUpdate().toSql(),
                        rs -> rs.getObject("id", UUID.class))
                .flatMap(locked -> findById(locked, true));
    }

    @Override
    public boolean isNameTaken(String userName, @Nullable UUID except) {
        Select others = new Select(ResourceColumns.USERS.view())
                .and("""
                        id IN (SELECT id FROM users WHERE email = LOWER(?) AND deleted_at IS NULL
                        UNION ALL
                        SELECT user_id FROM scim_users WHERE LOWER(user_name) = LOWER(?))""", userName, userName);
        if (except != null) {
            others.and("id <> ?", except);
        }
        return jdbc.exists(others.toExists());
    }

    @Override
    public void remember(UUID userId, UserProfile profile) {
        jdbc.execute(new SqlStatement("""
                INSERT INTO scim_users (user_id, user_name, external_id, given_name, family_name)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (user_id) DO UPDATE SET user_name = EXCLUDED.user_name, external_id = EXCLUDED.external_id,
                given_name = EXCLUDED.given_name, family_name = EXCLUDED.family_name,
                version = scim_users.version + 1""",
                Arrays.asList(userId, profile.userName(), profile.externalId(), profile.givenName(),
                        profile.familyName())));
    }

    @Override
    public void forget(UUID userId) {
        jdbc.execute(new Delete(TABLE).where("user_id", userId).toSql());
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(TABLE)
                .withName("provisioning")
                .copying("created_at", "user_name", "external_id", "given_name", "family_name");
    }

    private static ProvisionedUser mapRow(ResultSet rs) throws SQLException {
        UserProfile profile = UserProfile.builder()
                .userName(rs.getString("user_name"))
                .email(rs.getString("email"))
                .externalId(rs.getString("external_id"))
                .fullName(rs.getString("full_name"))
                .givenName(rs.getString("given_name"))
                .familyName(rs.getString("family_name"))
                .active(rs.getBoolean("is_active"))
                .build();
        return new ProvisionedUser(rs.getObject("id", UUID.class), profile, List.of(), rs.getLong("version"),
                rs.getObject("created_at", OffsetDateTime.class), rs.getObject("updated_at", OffsetDateTime.class));
    }
}
