package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authorization.application.dto.group.GroupColumn;
import org.janus.modules.authorization.application.dto.group.GroupFilterDTO;
import org.janus.modules.authorization.application.dto.group.GroupMemberColumn;
import org.janus.modules.authorization.application.dto.group.GroupMemberFilterDTO;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.group.GroupMember;
import org.janus.modules.authorization.domain.group.GroupName;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.personal.HasPersonalData;
import org.janus.shared.infrastructure.persistence.personal.PersonalData;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.jspecify.annotations.Nullable;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Gatherers;

import static java.util.stream.Collectors.toSet;

@ApplicationScoped
public class GroupRepositoryJdbc extends GenericJdbcRepository<GroupEntity>
        implements GroupRepository, HasPersonalData {

    private static final String MEMBERS = "group_members";
    private static final String ROLES = "group_roles";

    /**
     * A statement cannot have more than some ten thousands of values, and a group may have more members.
     */
    private static final int AT_ONCE = 1000;

    @Override
    public Page<GroupEntity> findAll(GroupFilterDTO filter) {
        Select select = select(filter)
                .filterText("name", filter.getName(), filter.getNameMatch())
                .filterText("description", filter.getDescription(), filter.getDescriptionMatch())
                .filterEqual("external_id", filter.getExternalId())
                .filterEqual("is_provisioned", filter.getIsProvisioned());
        if (filter.getMemberId() != null) {
            select.and("id IN (SELECT group_id FROM group_members WHERE user_id = ?)", filter.getMemberId());
        }
        if (filter.getRoleId() != null) {
            select.and("id IN (SELECT group_id FROM group_roles WHERE role_id = ?)", filter.getRoleId());
        }
        return page(select, filter, GroupColumn.CREATED_AT);
    }

    @Override
    public Page<GroupMember> findMembers(UUID groupId, GroupMemberFilterDTO filter) {
        Select members = new Select(MEMBERS)
                .where("group_id", groupId)
                .filterEqual("user_id", filter.getUserId())
                .filterEqual("added_by", filter.getAddedById())
                .filterBetween("created_at", filter.getCreatedAtMin(), filter.getCreatedAtMax());
        return jdbc.page(members, filter, GroupMemberColumn.CREATED_AT, rs -> new GroupMember(
                rs.getObject("group_id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getObject("added_by", UUID.class),
                rs.getObject("created_at", OffsetDateTime.class)));
    }

    @Override
    public boolean isMember(UUID groupId, UUID userId) {
        return jdbc.exists(new Select(MEMBERS).where("group_id", groupId).where("user_id", userId).toExists());
    }

    @Override
    public boolean addMember(UUID groupId, UUID userId, @Nullable UUID operatorId) {
        return jdbc.execute(new Insert(MEMBERS)
                .set("group_id", groupId)
                .set("user_id", userId)
                .set("added_by", operatorId)
                .onConflictDoNothing()
                .toSql()) == 1;
    }

    @Override
    public boolean removeMember(UUID groupId, UUID userId) {
        return jdbc.execute(new Delete(MEMBERS).where("group_id", groupId).where("user_id", userId).toSql()) == 1;
    }

    @Override
    public Set<UUID> findMemberIds(UUID groupId) {
        return new HashSet<>(jdbc.list(new Select(MEMBERS).columns("user_id").where("group_id", groupId).toSql(),
                GroupRepositoryJdbc::userOf));
    }

    @Override
    public Set<UUID> addMembers(UUID groupId, Set<UUID> userIds, @Nullable UUID operatorId) {
        return some(userIds, ids -> {
            Select users = new Select("users").columns("CAST(? AS uuid), id, CAST(? AS uuid)")
                    .whereIn("id", ids).notDeleted();
            SqlStatement found = users.toSql();
            List<Object> values = new ArrayList<>(Arrays.asList(groupId, operatorId));
            values.addAll(found.parameters());
            return new SqlStatement("INSERT INTO group_members (group_id, user_id, added_by) " + found.sql()
                    + " ON CONFLICT DO NOTHING RETURNING user_id", values);
        });
    }

    @Override
    public Set<UUID> removeMembers(UUID groupId, Set<UUID> userIds) {
        return some(userIds, ids -> new Delete(MEMBERS).where("group_id", groupId).whereIn("user_id", ids)
                .returning("user_id").toSql());
    }

    /**
     * @return all users that the statements give back
     */
    private Set<UUID> some(Set<UUID> userIds, Function<List<UUID>, SqlStatement> statement) {
        return userIds.stream()
                .gather(Gatherers.windowFixed(AT_ONCE))
                .flatMap(ids -> jdbc.list(statement.apply(ids), GroupRepositoryJdbc::userOf).stream())
                .collect(toSet());
    }

    private static UUID userOf(ResultSet rs) throws SQLException {
        return rs.getObject("user_id", UUID.class);
    }

    @Override
    public List<UUID> removeFromAll(UUID userId) {
        return jdbc.list(new SqlStatement("""
                WITH removed AS (DELETE FROM group_members WHERE user_id = ? RETURNING group_id)
                UPDATE groups SET version = version + 1 WHERE id IN (SELECT group_id FROM removed)
                RETURNING id""", List.of(userId)), rs -> rs.getObject("id", UUID.class));
    }

    @Override
    public boolean addRole(UUID groupId, UUID roleId, @Nullable UUID operatorId) {
        return jdbc.execute(new Insert(ROLES)
                .set("group_id", groupId)
                .set("role_id", roleId)
                .set("assigned_by", operatorId)
                .onConflictDoNothing()
                .toSql()) == 1;
    }

    @Override
    public boolean removeRole(UUID groupId, UUID roleId) {
        return jdbc.execute(new Delete(ROLES).where("group_id", groupId).where("role_id", roleId).toSql()) == 1;
    }

    @Override
    public List<GroupName> findGroupsOf(UUID userId) {
        Select groups = new Select("group_members m")
                .join("groups g ON g.id = m.group_id")
                .columns("g.id, g.name")
                .where("m.user_id", userId)
                .and("g.deleted_at IS NULL")
                .orderBy("g.name");
        return jdbc.list(groups.toSql(), rs -> new GroupName(rs.getObject("id", UUID.class), rs.getString("name")));
    }

    @Override
    public List<UUID> findUsersInGroups(@Nullable UUID last, int limit) {
        Select users = new Select(MEMBERS).columns("DISTINCT user_id").orderBy("user_id").limit(limit);
        if (last != null) {
            users.and("user_id > ?", last);
        }
        return jdbc.list(users.toSql(), rs -> rs.getObject("user_id", UUID.class));
    }

    @Override
    public PersonalData personalData() {
        return PersonalData.deleted(MEMBERS)
                .withName("groups")
                .copying("created_at AS since", "(SELECT name FROM groups WHERE id = group_id) AS name");
    }

    @Override
    protected String getTableName() {
        return "groups";
    }

    @Override
    protected void writeColumns(GroupEntity group, Columns columns) {
        columns.set("name", group.getName())
                .set("description", group.getDescription())
                .set("is_provisioned", group.getIsProvisioned())
                .set("external_id", group.getExternalId());
    }

    @Override
    protected GroupEntity mapRow(ResultSet rs) throws SQLException {
        GroupEntity group = new GroupEntity();
        mapBaseFields(group, rs);
        group.setName(rs.getString("name"));
        group.setDescription(rs.getString("description"));
        group.setIsProvisioned(rs.getBoolean("is_provisioned"));
        group.setExternalId(rs.getString("external_id"));
        return group;
    }
}
