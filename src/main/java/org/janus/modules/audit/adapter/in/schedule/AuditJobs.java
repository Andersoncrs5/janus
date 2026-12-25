package org.janus.modules.audit.adapter.in.schedule;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class AuditJobs {

    private static final Duration PAUSE = Duration.ofMinutes(1);

    private final IChainAuditRecordsUseCase chainRecords;
    private final Clock clock;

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
            boolean isMoreLeft;
            do {
                isMoreLeft = chainRecords.execute();
            } while (isMoreLeft);
        } catch (RuntimeException problem) {
            log.error("The records of the audit log do not get their places in the chain", problem);
            pausedUntil = clock.instant().plus(PAUSE);
        }
    }
}
