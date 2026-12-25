package org.janus.modules.scim.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.scim.domain.resource.Found;
import org.janus.modules.scim.domain.resource.ProvisionedGroup;
import org.janus.modules.scim.domain.resource.ResourceSearch;
import org.janus.modules.scim.port.out.ScimGroupRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ScimGroupRepositoryJdbc implements ScimGroupRepository {

    private final JdbcExecutor jdbc;
    private final ResourceQuery resources;

    @Override
    public Optional<Found<ProvisionedGroup>> findAll(ResourceSearch search, boolean withMembers) {
        return resources.find(search, ResourceColumns.GROUPS, ScimGroupRepositoryJdbc::mapRow)
                .map(found -> withMembers ? withMembers(found) : found);
    }

    private Found<ProvisionedGroup> withMembers(Found<ProvisionedGroup> found) {
        Map<UUID, Set<UUID>> members = membersOf(found.items().stream().map(ProvisionedGroup::id).toList());
        return found.map(group -> group.withMembers(members.getOrDefault(group.id(), Set.of())));
    }

    private Map<UUID, Set<UUID>> membersOf(List<UUID> groupIds) {
        Map<UUID, Set<UUID>> members = new HashMap<>();
        jdbc.list(new Select("group_members").columns("group_id, user_id").whereIn("group_id", groupIds)
                .orderBy("created_at", "user_id").toSql(), rs -> members
                .computeIfAbsent(rs.getObject("group_id", UUID.class), group -> new LinkedHashSet<>())
                .add(rs.getObject("user_id", UUID.class)));
        return members;
    }

    @Override
    public Optional<ProvisionedGroup> findById(UUID id, boolean withMembers) {
        return jdbc.first(new Select(ResourceColumns.GROUPS.view()).where("id", id).toSql(),
                        ScimGroupRepositoryJdbc::mapRow)
                .map(group -> withMembers
                        ? group.withMembers(membersOf(List.of(id)).getOrDefault(id, Set.of()))
                        : group);
    }

    @Override
    public Optional<ProvisionedGroup> findByIdForUpdate(UUID id) {
        return jdbc.first(new Select("groups").columns("id").where("id", id).notDeleted().forUpdate().toSql(),
                        rs -> rs.getObject("id", UUID.class))
                .flatMap(locked -> findById(locked, true));
    }

    private static ProvisionedGroup mapRow(ResultSet rs) throws SQLException {
        return new ProvisionedGroup(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("external_id"),
                null, rs.getLong("version"), rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class));
    }
}
