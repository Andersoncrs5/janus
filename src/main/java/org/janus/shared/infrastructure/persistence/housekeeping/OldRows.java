package org.janus.shared.infrastructure.persistence.housekeeping;

import java.time.Duration;

/**
 * The rows of a table that are of no use anymore.
 *
 * @param since   the column with the date that their age counts from
 * @param keepFor how long they stay after that date
 */
public record OldRows(String table, String since, Duration keepFor) {
}
