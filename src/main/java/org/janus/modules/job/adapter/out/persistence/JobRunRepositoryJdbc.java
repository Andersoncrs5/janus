package org.janus.modules.job.adapter.out.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.application.dto.JobHistoryFilterDTO;
import org.janus.modules.job.application.dto.JobRunColumn;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.domain.RunTrigger;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.retention.History;
import org.janus.shared.domain.retention.Retentions;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Insert;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.persistence.query.Update;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class JobRunRepositoryJdbc implements JobRunRepository, HasOldRows {

    private static final String TABLE = "cron_job_runs";

    private final JdbcExecutor jdbc;
    private final Retentions retentions;

    @Override
    public boolean start(JobRun run) {
        return jdbc.execute(new Insert(TABLE)
                .set("id", run.id())
                .set("job", run.job())
                .set("trigger", run.trigger())
                .set("started_by_type", run.startedBy() == null ? null : run.startedBy().type())
                .set("started_by_id", run.startedBy() == null ? null : run.startedBy().id())
                .set("instance", run.instance())
                .set("status", run.status())
                .set("started_at", run.startedAt())
                .set("last_seen_at", run.lastSeenAt())
                .onConflictDoNothing()
                .toSql()) > 0;
    }

    @Override
    public void finish(JobRun run) {
        jdbc.execute(new Update(TABLE)
                .set("status", run.status())
                .set("report", run.report())
                .set("finished_at", run.finishedAt())
                .set("traceparent", run.traceparent())
                .where("id", run.id())
                .where("status", RunStatus.RUNNING)
                .toSql());
    }

    @Override
    public void see(Set<UUID> runs, OffsetDateTime now) {
        jdbc.execute(new Update(TABLE).set("last_seen_at", now).whereIn("id", runs).toSql());
    }

    @Override
    public List<JobRun> lose(OffsetDateTime notSeenSince, OffsetDateTime now, String reason) {
        return jdbc.list(new Update(TABLE)
                .set("status", RunStatus.LOST)
                .set("report", reason)
                .set("finished_at", now)
                .where("status", RunStatus.RUNNING)
                .and("last_seen_at < ?", notSeenSince)
                .returning("*")
                .toSql(), JobRunRepositoryJdbc::mapRow);
    }

    @Override
    public Optional<JobRun> findById(UUID id) {
        return jdbc.first(new Select(TABLE).where("id", id).toSql(), JobRunRepositoryJdbc::mapRow);
    }

    @Override
    public List<JobRun> findLast(Set<String> jobs) {
        return jdbc.list(new SqlStatement("""
                SELECT DISTINCT ON (job) * FROM cron_job_runs WHERE job = ANY (?) ORDER BY job, started_at DESC""",
                List.of((Object) jobs.toArray(String[]::new))), JobRunRepositoryJdbc::mapRow);
    }

    @Override
    public Page<JobRun> findAll(String job, JobRunFilterDTO filter) {
        return page(new Select(TABLE).where("job", job), filter);
    }

    @Override
    public Page<JobRun> findAll(JobHistoryFilterDTO filter) {
        return page(new Select(TABLE).filterCode("job", filter.getJob(), filter.getJobMatch()), filter);
    }

    private Page<JobRun> page(Select select, JobRunFilterDTO filter) {
        select.filterEqual("status", filter.getStatus())
                .filterEqual("trigger", filter.getTrigger())
                .filterEqual("started_by_id", filter.getStartedById())
                .filterCode("instance", filter.getInstance(), filter.getInstanceMatch())
                .filterBetween("started_at", filter.getStartedAtMin(), filter.getStartedAtMax())
                .filterBetween("finished_at", filter.getFinishedAtMin(), filter.getFinishedAtMax());
        return jdbc.page(select, filter, JobRunColumn.STARTED_AT, JobRunRepositoryJdbc::mapRow);
    }

    @Override
    public OldRows oldRows() {
        return new OldRows(TABLE, "started_at", retentions.of(History.JOB_RUNS));
    }

    private static JobRun mapRow(ResultSet rs) throws SQLException {
        String startedBy = rs.getString("started_by_type");
        return new JobRun(
                rs.getObject("id", UUID.class),
                rs.getString("job"),
                EnumValue.of(RunTrigger.class, rs.getString("trigger")),
                startedBy == null ? null
                        : new Actor(EnumValue.of(Actor.Type.class, startedBy), rs.getObject("started_by_id", UUID.class), null),
                rs.getString("instance"),
                EnumValue.of(RunStatus.class, rs.getString("status")),
                rs.getString("report"),
                rs.getObject("started_at", OffsetDateTime.class),
                rs.getObject("last_seen_at", OffsetDateTime.class),
                rs.getObject("finished_at", OffsetDateTime.class),
                rs.getString("traceparent"));
    }
}
