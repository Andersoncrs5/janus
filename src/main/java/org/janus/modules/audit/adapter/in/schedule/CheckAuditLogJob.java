package org.janus.modules.audit.adapter.in.schedule;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.chain.IntegrityReport;
import org.janus.modules.audit.port.in.chain.ICheckAuditLogUseCase;
import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * What it says about the last record is of use when it is kept somewhere else, as logs usually are: who can change the
 * whole database cannot change what the log said yesterday.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CheckAuditLogJob implements Job {

    private final ICheckAuditLogUseCase checkLog;
    private final MeterRegistry meters;
    private final AtomicInteger problems = new AtomicInteger();

    @Override
    public String name() {
        return "check-audit-log";
    }

    @Override
    public String description() {
        return "Finds out whether somebody changed the audit log";
    }

    @Override
    public JobReport run() {
        IntegrityReport report = checkLog.execute();
        problems.set(report.problems().size());
        // Only the instance that checked the log knows about it
        Gauge.builder("janus.audit.problems", problems, AtomicInteger::get).register(meters);
        return report.isIntact()
                ? JobReport.done("The audit log is intact: it has %d records, and the hash of the last one, %d, is %s"
                        .formatted(report.records(), report.last().position(), report.last().hash()))
                : JobReport.needsSomebody("Somebody changed the audit log: " + report.problems());
    }
}
