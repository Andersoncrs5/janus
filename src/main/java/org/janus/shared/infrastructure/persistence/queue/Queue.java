package org.janus.shared.infrastructure.persistence.queue;

import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.List;

/**
 * Rows that wait for somebody to take care of them.
 *
 * @param name    what the metrics call it
 * @param since   the column that says since when a row waits
 * @param waiting which rows of the table wait
 */
public record Queue(String name, String table, String since, String waiting) {

    SqlStatement measure() {
        return new SqlStatement("SELECT count(*) AS size, min(%s) AS oldest FROM %s WHERE %s"
                .formatted(since, table, waiting), List.of());
    }
}
