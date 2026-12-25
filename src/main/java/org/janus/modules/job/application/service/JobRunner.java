package org.janus.modules.job.application.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.domain.validations.Texts;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs jobs in this instance, each one in a trace of its own.
 */
@Slf4j
@ApplicationScoped
public class JobRunner {

    /**
     * It failed, but runs again soon, so nobody has to do anything yet.
     */
    private static final String POSTPONED = "postponed";

    private final JobCatalog catalog;
    private final JobRunRepository runs;
    private final JobArchive archive;
    private final Tracer tracer;
    private final MeterRegistry meters;
    private final Clock clock;
    private final Set<UUID> running = ConcurrentHashMap.newKeySet();

    public JobRunner(JobCatalog catalog, JobRunRepository runs, JobArchive archive, Tracer tracer, MeterRegistry meters,
                     Clock clock) {
        this.catalog = catalog;
        this.runs = runs;
        this.archive = archive;
        this.tracer = tracer;
        this.meters = meters;
        this.clock = clock;
        beginWithZero();
    }

    /**
     * Prometheus sees what goes up, but not what begins with one. So it would miss the first failure of a job.
     */
    private void beginWithZero() {
        for (String job : catalog.names()) {
            timer(job, RunStatus.SUCCEEDED.getValue());
            timer(job, RunStatus.FAILED.getValue());
            timer(job, POSTPONED);
        }
    }

    private Timer timer(String job, String outcome) {
        return Timer.builder("janus.job.runs")
                .tag("name", job)
                .tag("outcome", outcome)
                .register(meters);
    }

    /**
     * Returns when the job is over.
     */
    public void run(JobRun run) {
        Job job = catalog.find(run.job()).orElseThrow();
        running.add(run.id());
        Span span = tracer.spanBuilder("job " + run.job())
                .setAttribute("janus.job.run", run.id().toString())
                .startSpan();
        try (Scope _ = span.makeCurrent()) {
            JobReport report = run(job);
            if (!report.isGood()) {
                span.setStatus(StatusCode.ERROR, report.text());
            }
            finish(run, report);
        } finally {
            span.end();
            running.remove(run.id());
        }
    }

    private static JobReport run(Job job) {
        try {
            JobReport report = job.run();
            if (report.isGood()) {
                log.info("The job {} is done: {}", job.name(), report.text());
            } else {
                log.error("The job {} failed: {}", job.name(), Texts.forLog(report.text()));
            }
            return report;
        } catch (RuntimeException problem) {
            String why = problem.getClass().getSimpleName() + ": " + problem.getMessage();
            log.error("The job {} failed: {}", job.name(), why, problem);
            return JobReport.failed(why);
        }
    }

    private void finish(JobRun run, JobReport report) {
        RunStatus status = report.isGood() ? RunStatus.SUCCEEDED : RunStatus.FAILED;
        OffsetDateTime now = OffsetDateTime.now(clock);
        boolean runsAgain = archive.finish(run.toBuilder().status(status).report(report.text()).finishedAt(now)
                .traceparent(RequestTrace.current()).build(), report.mayRecover());
        timer(run.job(), runsAgain ? POSTPONED : status.getValue()).record(Duration.between(run.startedAt(), now));
    }

    /**
     * Tells the other instances that the jobs of this one still run.
     */
    public void showSignOfLife() {
        Set<UUID> alive = Set.copyOf(running);
        if (!alive.isEmpty()) {
            runs.see(alive, OffsetDateTime.now(clock));
        }
    }
}
