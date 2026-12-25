package org.janus.shared.domain.base;

import jakarta.annotation.Nullable;

import java.util.List;
import java.util.Optional;

public interface GenericRepository<T extends BaseEntity, ID> {

    T save(T entity);

    List<T> findAll();

    /**
     * Goes through all records, some at a time.
     *
     * @param last where the last part ended, {@code null} for the first one
     */
    List<ID> findIdsAfter(@Nullable ID last, int limit);

    T insert(T entity);

    int deleteById(ID id);

    int deleteById(ID id, long expectedVersion);

    int deleteAll();

    int deleteAllById(List<ID> ids);

    // =========================================================
    // RESTORE & FORCE DELETE
    // =========================================================

    int restoreById(ID id);

    int restoreAllByIds(List<ID> ids);

    int deleteForceById(ID id);

    int deleteAllForceById(List<ID> ids);

    // =========================================================
    // READ
    // =========================================================

    Optional<T> findById(ID id);

    Optional<T> findByIdForUpdate(ID id);

    boolean existsById(ID id);

    long count();

    List<T> insertAll(List<T> entities);

    List<T> saveAll(List<T> entities);

    long countWithDeleted();

    boolean existsAllByIds(List<ID> ids);

    List<T> findAllDeleted();

    Optional<T> findByIdWithDeleted(ID id);
}
