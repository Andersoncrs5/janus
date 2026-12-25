package org.janus.shared.infrastructure.persistence.housekeeping;

import org.janus.shared.domain.retention.Retention;

import java.time.Duration;

/**
 * The rows of a table that are of no use anymore.
 *
 * @param since     the column with the date that their age counts from. Without a date a row stays
 * @param retention how long they stay after that date
 */
public record OldRows(String table, String since, Retention retention) {

    public OldRows(String table, String since, Duration keepFor) {
        this(table, since, Retention.of(keepFor));
    }
}
