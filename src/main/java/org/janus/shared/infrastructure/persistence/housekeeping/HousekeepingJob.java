package org.janus.shared.infrastructure.persistence.housekeeping;

import io.quarkiverse.shedlock.providers.jdbc.runtime.JdbcSchedulerLock;
import io.quarkus.arc.All;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@ApplicationScoped
public class HousekeepingJob {

    /**
     * How many rows go at a time, so that no transaction takes long.
     */
    private static final int BATCH = 5_000;

    private final List<HasOldRows> tables;
    private final JdbcExecutor jdbc;
    private final Clock clock;

    HousekeepingJob(@All List<HasOldRows> tables, JdbcExecutor jdbc, Clock clock) {
        this.tables = tables;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @JdbcSchedulerLock
    @Scheduled(identity = "delete-old-rows", cron = "{janus.jobs.delete-old-rows}")
    void deleteOldRows() {
        for (HasOldRows table : tables) {
            OldRows rows = table.oldRows();
            try {
                log.info("{} old rows deleted from {}", delete(rows), rows.table());
            } catch (RuntimeException problem) {
                log.error("Could not delete the old rows of {}", rows.table(), problem);
            }
        }
    }

    private long delete(OldRows rows) {
        SqlStatement statement = new SqlStatement(
                "DELETE FROM %1$s WHERE ctid = ANY (ARRAY(SELECT ctid FROM %1$s WHERE %2$s < ? LIMIT %3$d))"
                        .formatted(rows.table(), rows.since(), BATCH),
                List.of(OffsetDateTime.now(clock).minus(rows.keepFor())));

        long total = 0;
        int deleted;
        do {
            deleted = jdbc.execute(statement);
            total += deleted;
        } while (deleted == BATCH);
        return total;
    }
}
