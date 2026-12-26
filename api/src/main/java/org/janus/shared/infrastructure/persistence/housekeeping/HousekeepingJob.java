package org.janus.shared.infrastructure.persistence.housekeeping;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@ApplicationScoped
public class HousekeepingJob implements Job {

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

    @Override
    public String name() {
        return "delete-old-rows";
    }

    @Override
    public String description() {
        return "Deletes what is of no use anymore from the database, such as sessions that ended long ago";
    }

    @Override
    public JobReport run() {
        long total = 0;
        List<String> failed = new ArrayList<>();
        for (HasOldRows table : tables) {
            OldRows rows = table.oldRows();
            try {
                long deleted = delete(rows);
                total += deleted;
                log.info("{} old rows deleted from {}", deleted, rows.table());
            } catch (RuntimeException problem) {
                failed.add(rows.table());
                log.error("Could not delete the old rows of {}", rows.table(), problem);
            }
        }
        return failed.isEmpty()
                ? JobReport.done(total + " old rows deleted")
                : JobReport.failed(total + " old rows deleted, but not the ones of " + String.join(", ", failed));
    }

    private long delete(OldRows rows) {
        return rows.retention().limit(OffsetDateTime.now(clock)).map(limit -> deleteOlderThan(limit, rows)).orElse(0L);
    }

    private long deleteOlderThan(OffsetDateTime limit, OldRows rows) {
        SqlStatement statement = new SqlStatement(
                "DELETE FROM %1$s WHERE ctid = ANY (ARRAY(SELECT ctid FROM %1$s WHERE %2$s < ? LIMIT %3$d))"
                        .formatted(rows.table(), rows.since(), BATCH),
                List.of(limit));

        long total = 0;
        int deleted;
        do {
            deleted = jdbc.execute(statement);
            total += deleted;
        } while (deleted == BATCH);
        return total;
    }
}
