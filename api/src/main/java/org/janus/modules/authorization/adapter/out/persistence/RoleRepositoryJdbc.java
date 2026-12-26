package org.janus.modules.authorization.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.modules.authorization.application.dto.role.RoleColumn;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.infrastructure.persistence.jdbc.GenericJdbcRepository;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Select;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static java.util.Objects.requireNonNullElse;

@ApplicationScoped
public class RoleRepositoryJdbc extends GenericJdbcRepository<RoleEntity> implements RoleRepository {

    @Override
    public Page<RoleEntity> findAll(RoleFilterDTO filter) {
        Select select = select(filter)
                .filterText("name", filter.getName(), filter.getNameMatch())
                .filterText("slug", filter.getSlug(), filter.getSlugMatch())
                .filterText("description", filter.getDescription(), filter.getDescriptionMatch())
                .filterEqual("is_active", filter.getIsActive())
                .filterEqual("is_system", filter.getIsSystem());
        return page(select, filter, RoleColumn.CREATED_AT);
    }

    @Override
    public Optional<RoleEntity> findBySlug(String slug) {
        return first(select().where("slug", slug));
    }

    @Override
    public Optional<RoleEntity> findByName(String name) {
        return first(select().where("name", name));
    }

    @Override
    public boolean existsByName(String name) {
        return exists(select().where("name", name));
    }

    @Override
    public List<RoleEntity> findByGroupId(UUID groupId) {
        return list(select()
                .and("id IN (SELECT role_id FROM group_roles WHERE group_id = ?)", groupId)
                .orderBy("slug"));
    }

    @Override
    protected String getTableName() {
        return "roles";
    }

    @Override
    protected void writeColumns(RoleEntity role, Columns columns) {
        columns.set("slug", role.getSlug())
                .set("name", role.getName())
                .set("description", role.getDescription())
                .set("is_active", requireNonNullElse(role.getIsActive(), true))
                .set("is_system", requireNonNullElse(role.getIsSystem(), false));
    }

    @Override
    protected RoleEntity mapRow(ResultSet rs) throws SQLException {
        RoleEntity role = new RoleEntity();
        mapBaseFields(role, rs);
        role.setName(rs.getString("name"));
        role.setSlug(rs.getString("slug"));
        role.setDescription(rs.getString("description"));
        role.setIsActive(rs.getBoolean("is_active"));
        role.setIsSystem(rs.getBoolean("is_system"));
        return role;
    }
}
