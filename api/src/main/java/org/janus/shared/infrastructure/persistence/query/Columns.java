package org.janus.shared.infrastructure.persistence.query;

/**
 * Receives the columns of an entity when it is written, for both INSERT and UPDATE.
 */
public interface Columns {

    Columns set(String column, Object value);

    /**
     * Sets a column that never changes after the row is created.
     */
    Columns setOnInsert(String column, Object value);
}
