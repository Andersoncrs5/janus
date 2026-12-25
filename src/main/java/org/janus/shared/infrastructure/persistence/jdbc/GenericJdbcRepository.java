package org.janus.shared.infrastructure.persistence.jdbc;

import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import org.janus.shared.domain.base.BaseEntity;
import org.janus.shared.domain.base.FilterBaseDTO;
import org.janus.shared.domain.base.GenericRepository;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.page.SortField;
import org.janus.shared.infrastructure.persistence.query.Columns;
import org.janus.shared.infrastructure.persistence.query.Delete;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Operations every table with the columns of {@link BaseEntity} supports: soft delete, optimistic locking and paging.
 */
public abstract class GenericJdbcRepository<T extends BaseEntity> implements GenericRepository<T, UUID> {

    @Inject
    protected JdbcExecutor jdbc;

    protected abstract String getTableName();

    protected abstract T mapRow(ResultSet rs) throws SQLException;

    /**
     * Writes the columns of the entity, except the ones of {@link BaseEntity}.
     */
    protected abstract void writeColumns(T entity, Columns columns);

    // ---------------------------------------------------------------- read

    @Override
    public List<T> findAll() {
        return list(select());
    }

    @Override
    public List<UUID> findIdsAfter(@Nullable UUID last, int limit) {
        Select ids = select().columns("id").orderBy("id").limit(limit);
        if (last != null) {
            ids.and("id > ?", last);
        }
        return jdbc.list(ids.toSql(), rs -> rs.getObject("id", UUID.class));
    }

    @Override
    public List<T> findAllDeleted() {
        return list(new Select(getTableName()).and("deleted_at IS NOT NULL"));
    }

    @Override
    public Optional<T> findById(UUID id) {
        return id == null ? Optional.empty() : first(select().where("id", id));
    }

    @Override
    public Optional<T> findByIdWithDeleted(UUID id) {
        return id == null ? Optional.empty() : first(new Select(getTableName()).where("id", id));
    }

    @Override
    public Optional<T> findByIdForUpdate(UUID id) {
        return id == null ? Optional.empty() : first(select().where("id", id).forUpdate());
    }

    @Override
    public boolean existsById(UUID id) {
        return id != null && exists(select().where("id", id));
    }

    @Override
    public boolean existsAllByIds(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        Set<UUID> distinct = Set.copyOf(ids);
        return count(select().whereIn("id", distinct)) == distinct.size();
    }

    @Override
    public long count() {
        return count(select());
    }

    @Override
    public long countWithDeleted() {
        return count(new Select(getTableName()));
    }

    // ---------------------------------------------------------------- write

    @Override
    public T insert(T entity) {
        if (entity.getId() == null) {
            entity.setId(UUID.randomUUID());
        }
        Insert insert = new Insert(getTableName())
                .set("id", entity.getId())
                .set("created_at", entity.getCreatedAt())
                .returning("version", "created_at", "updated_at");
        writeColumns(entity, insert);
        return jdbc.first(insert.toSql(), rs -> refresh(entity, rs)).orElseThrow();
    }

    @Override
    public List<T> insertAll(List<T> entities) {
        return entities == null ? List.of() : entities.stream().map(this::insert).toList();
    }

    /**
     * Inserts a new entity, or updates the row if nobody changed it since the entity was read.
     */
    @Override
    public T save(T entity) {
        if (!existsById(entity.getId())) {
            return insert(entity);
        }
        Update update = new Update(getTableName());
        writeColumns(entity, update);
        update.setExpression("version = version + 1")
                .setExpression("updated_at = CURRENT_TIMESTAMP")
                .where("id", entity.getId())
                .where("version", Objects.requireNonNullElse(entity.getVersion(), 0L))
                .notDeleted()
                .returning("version", "created_at", "updated_at");
        return jdbc.first(update.toSql(), rs -> refresh(entity, rs))
                .orElseThrow(() -> new OptimisticLockException(
                        "Row " + entity.getId() + " of " + getTableName() + " was changed by someone else"));
    }

    @Override
    public List<T> saveAll(List<T> entities) {
        return entities == null ? List.of() : entities.stream().map(this::save).toList();
    }

    // ---------------------------------------------------------------- delete and restore

    @Override
    public int deleteById(UUID id) {
        return execute(softDelete().where("id", id));
    }

    @Override
    public int deleteById(UUID id, long expectedVersion) {
        return execute(softDelete().where("id", id).where("version", expectedVersion));
    }

    @Override
    public int deleteAll() {
        return execute(softDelete());
    }

    @Override
    public int deleteAllById(List<UUID> ids) {
        return isEmpty(ids) ? 0 : execute(softDelete().whereIn("id", ids));
    }

    @Override
    public int restoreById(UUID id) {
        return execute(restore().where("id", id));
    }

    @Override
    public int restoreAllByIds(List<UUID> ids) {
        return isEmpty(ids) ? 0 : execute(restore().whereIn("id", ids));
    }

    @Override
    public int deleteForceById(UUID id) {
        return jdbc.execute(new Delete(getTableName()).where("id", id).toSql());
    }

    @Override
    public int deleteAllForceById(List<UUID> ids) {
        return isEmpty(ids) ? 0 : jdbc.execute(new Delete(getTableName()).whereIn("id", ids).toSql());
    }

    // ---------------------------------------------------------------- building blocks for subclasses

    /**
     * Selects the rows that are not deleted.
     */
    protected Select select() {
        return new Select(getTableName()).notDeleted();
    }

    /**
     * Selects by the filters every list accepts. Deleted rows show up only when the filter asks for them.
     */
    protected Select select(FilterBaseDTO filter) {
        Select select = new Select(getTableName())
                .filterEqual("id", filter.getId())
                .filterFrom("version", filter.getVersionMin())
                .filterTo("version", filter.getVersionMax())
                .filterFrom("created_at", filter.getCreatedAtMin())
                .filterTo("created_at", filter.getCreatedAtMax())
                .filterFrom("updated_at", filter.getUpdatedAtMin())
                .filterTo("updated_at", filter.getUpdatedAtMax());
        if (!Boolean.TRUE.equals(filter.getSeeDeleted())) {
            return select.notDeleted();
        }
        return select
                .filterFrom("deleted_at", filter.getDeletedAtMin())
                .filterTo("deleted_at", filter.getDeletedAtMax());
    }

    protected Page<T> page(Select select, FilterBaseDTO filter, List<? extends SortField> orders) {
        long total = count(select);
        if (total == 0) {
            return Page.empty(filter.getPage(), filter.getSize());
        }
        if (orders != null) {
            orders.forEach(order -> select.orderBy(order.getColumn() + " " + order.getDirection()));
        }
        // The id breaks ties, otherwise rows could repeat or vanish between pages.
        select.orderBy("id ASC").limit(filter.getSize()).offset(filter.getOffset());
        return Page.of(list(select), total, filter.getPage(), filter.getSize());
    }

    protected List<T> list(Select select) {
        return jdbc.list(select.toSql(), this::mapRow);
    }

    protected Optional<T> first(Select select) {
        return jdbc.first(select.limit(1).toSql(), this::mapRow);
    }

    protected boolean exists(Select select) {
        return jdbc.exists(select.toExists());
    }

    protected long count(Select select) {
        return jdbc.count(select.toCount());
    }

    protected int execute(Update update) {
        return jdbc.execute(update.toSql());
    }

    protected Update update() {
        return new Update(getTableName()).notDeleted();
    }

    protected Update softDelete() {
        return update()
                .setExpression("deleted_at = CURRENT_TIMESTAMP")
                .setExpression("version = version + 1");
    }

    /**
     * Copies the columns of {@link BaseEntity}. Call it first in {@link #mapRow}.
     */
    protected void mapBaseFields(T entity, ResultSet rs) throws SQLException {
        entity.setId(rs.getObject("id", UUID.class));
        entity.setDeletedAt(rs.getObject("deleted_at", OffsetDateTime.class));
        refresh(entity, rs);
    }

    private T refresh(T entity, ResultSet rs) throws SQLException {
        entity.setVersion(rs.getLong("version"));
        entity.setCreatedAt(rs.getObject("created_at", OffsetDateTime.class));
        entity.setUpdatedAt(rs.getObject("updated_at", OffsetDateTime.class));
        return entity;
    }

    private Update restore() {
        return new Update(getTableName())
                .setExpression("deleted_at = NULL")
                .setExpression("version = version + 1")
                .and("deleted_at IS NOT NULL");
    }

    private static boolean isEmpty(List<UUID> ids) {
        return ids == null || ids.isEmpty();
    }
}
