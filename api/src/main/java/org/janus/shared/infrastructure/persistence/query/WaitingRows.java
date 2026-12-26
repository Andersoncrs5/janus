package org.janus.shared.infrastructure.persistence.query;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The statements for a table whose rows wait for their turn, and go away when they are done. The table has the columns
 * {@code id}, {@code attempts}, {@code next_attempt_at} and {@code expires_at}.
 */
public record WaitingRows(String table) {

    /**
     * Takes the rows that wait for longer. Nobody else gets them before the given time, so they come back only when who
     * took them is gone.
     */
    public SqlStatement claim(OffsetDateTime now, OffsetDateTime claimedUntil, int limit) {
        // An array, because PostgreSQL may run the query of an IN more than once, and then takes too many rows
        return new Update(table)
                .setExpression("attempts = attempts + 1")
                .set("next_attempt_at", claimedUntil)
                .and("""
                        id = ANY (ARRAY(
                        SELECT id FROM %s WHERE next_attempt_at <= ? AND expires_at > ?
                        ORDER BY next_attempt_at LIMIT ? FOR UPDATE SKIP LOCKED))""".formatted(table), now, now, limit)
                .returning("*")
                .toSql();
    }

    public SqlStatement postpone(UUID id, OffsetDateTime nextAttemptAt) {
        return new Update(table).set("next_attempt_at", nextAttemptAt).where("id", id).toSql();
    }

    public SqlStatement delete(UUID id) {
        return new Delete(table).where("id", id).toSql();
    }
}
