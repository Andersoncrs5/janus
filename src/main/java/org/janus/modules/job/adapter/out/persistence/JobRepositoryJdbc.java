package org.janus.modules.job.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.persistence.queue.HasQueue;
import org.janus.shared.infrastructure.persistence.queue.Queue;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@ApplicationScoped
@RequiredArgsConstructor
public class JobRepositoryJdbc implements JobRepository, HasQueue {

    private static final String TABLE = "cron_jobs";

    private final JdbcExecutor jdbc;

    @Override
    public Optional<JobState> find(String name) {
        return jdbc.first(new Select(TABLE).where("name", name).toSql(), JobRepositoryJdbc::mapRow);
    }

    @Override
    public Optional<JobState> findForUpdate(String name) {
        return jdbc.first(new SqlStatement("SELECT * FROM cron_jobs WHERE name = ? FOR UPDATE", List.of(name)),
                JobRepositoryJdbc::mapRow);
    }

    @Override
    public List<JobState> findAll(Set<String> names) {
        return jdbc.list(new Select(TABLE).whereIn("name", names).orderBy("name").toSql(), JobRepositoryJdbc::mapRow);
    }

    @Override
    public void save(JobState job) {
        jdbc.execute(new SqlStatement("""
                INSERT INTO cron_jobs (name, description, cron, is_customized, is_enabled, next_run_at, failures)
                VALUES (?, ?, ?, ?, ?, CAST(? AS timestamptz), ?)
                ON CONFLICT (name) DO UPDATE SET description = excluded.description, cron = excluded.cron,
                is_customized = excluded.is_customized, is_enabled = excluded.is_enabled,
                next_run_at = excluded.next_run_at, failures = excluded.failures""",
                Arrays.asList(job.name(), job.description(), job.cron(), job.isCustomized(), job.isEnabled(),
                        job.nextRunAt(), job.failures())));
    }

    @Override
    public Optional<JobState> findDueForUpdate(Set<String> names, OffsetDateTime now) {
        return jdbc.first(new SqlStatement("""
                SELECT * FROM cron_jobs
                WHERE name = ANY (?) AND is_enabled AND next_run_at <= ?
                AND NOT EXISTS (SELECT 1 FROM cron_job_runs WHERE job = cron_jobs.name AND status = 'running')
                ORDER BY next_run_at LIMIT 1 FOR UPDATE SKIP LOCKED""",
                List.of(names.toArray(String[]::new), now)), JobRepositoryJdbc::mapRow);
    }

    /**
     * The ones that should run by now. They wait here for long only when no instance takes care of the jobs.
     */
    @Override
    public Queue queue() {
        return new Queue("jobs", TABLE, "next_run_at", "is_enabled AND next_run_at < now()");
    }

    private static JobState mapRow(ResultSet rs) throws SQLException {
        return new JobState(
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("cron"),
                rs.getBoolean("is_customized"),
                rs.getBoolean("is_enabled"),
                rs.getObject("next_run_at", OffsetDateTime.class),
                rs.getInt("failures"));
    }
}
