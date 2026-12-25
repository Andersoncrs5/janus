package org.janus.modules.activity.adapter.in.schedule;

import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.activity.port.in.request.ISaveRequestsUseCase;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class RequestJobs {

    private static final Duration PAUSE = Duration.ofSeconds(10);

    private final ISaveRequestsUseCase saveRequests;
    private final Clock clock;
    private volatile Instant pausedUntil = Instant.MIN;

    @Scheduled(identity = "save-requests", every = "{janus.jobs.save-requests-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void save() {
        if (clock.instant().isBefore(pausedUntil)) {
            return;
        }
        try {
            saveRequests.execute();
        } catch (RuntimeException problem) {
            log.warn("The requests cannot be saved now, and wait in the memory", problem);
            pausedUntil = clock.instant().plus(PAUSE);
        }
    }

    void stop(@Observes ShutdownEvent event) {
        try {
            saveRequests.execute();
        } catch (RuntimeException problem) {
            log.warn("The last requests are only in this log", problem);
        }
    }
}
