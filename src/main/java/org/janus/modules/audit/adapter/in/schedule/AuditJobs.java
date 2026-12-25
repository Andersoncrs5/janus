package org.janus.modules.audit.adapter.in.schedule;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkiverse.shedlock.providers.jdbc.runtime.JdbcSchedulerLock;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.audit.domain.chain.IntegrityReport;
import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;
import org.janus.modules.audit.port.in.chain.ICheckAuditLogUseCase;
import org.janus.modules.audit.port.in.chain.IForgetAuditRecordsUseCase;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class AuditJobs {

    private static final Duration PAUSE = Duration.ofMinutes(1);

    private final IChainAuditRecordsUseCase chainRecords;
    private final ICheckAuditLogUseCase checkLog;
    private final IForgetAuditRecordsUseCase forgetRecords;
    private final Clock clock;
    private final MeterRegistry meters;
    private final AtomicInteger problems = new AtomicInteger();

    private volatile Instant pausedUntil = Instant.MIN;

    /**
     * The records do not get their places when they are written, because then no two changes could happen at once.
     */
    @Scheduled(identity = "chain-audit-records", every = "{janus.jobs.chain-audit-records-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void chain() {
        if (clock.instant().isBefore(pausedUntil)) {
            return;
        }
        try {
            untilNothingIsLeft(chainRecords::execute);
        } catch (RuntimeException problem) {
            log.error("The records of the audit log do not get their places in the chain", problem);
            pausedUntil = clock.instant().plus(PAUSE);
        }
    }

    @JdbcSchedulerLock
    @Scheduled(identity = "forget-audit-records", cron = "{janus.jobs.forget-audit-records}")
    void forget() {
        untilNothingIsLeft(forgetRecords::execute);
    }

    /**
     * Each part of the work is a transaction, so that none of them takes long.
     */
    private static void untilNothingIsLeft(BooleanSupplier part) {
        boolean isMoreLeft;
        do {
            isMoreLeft = part.getAsBoolean();
        } while (isMoreLeft);
    }

    /**
     * The line about the last record is of use when it is kept somewhere else, as logs usually are: who can change the
     * whole database cannot change what the log said yesterday.
     */
    @JdbcSchedulerLock
    @Scheduled(identity = "check-audit-log", cron = "{janus.jobs.check-audit-log}")
    void check() {
        IntegrityReport report = checkLog.execute();
        problems.set(report.problems().size());
        // Only the instance that checked the log knows about it
        Gauge.builder("janus.audit.problems", problems, AtomicInteger::get).register(meters);
        if (report.isIntact()) {
            log.info("The audit log is intact: it has {} records, and the hash of the last one, {}, is {}",
                    report.records(), report.last().position(), report.last().hash());
        } else {
            log.error("Somebody changed the audit log: {}", report.problems());
        }
    }
}
