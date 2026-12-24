package org.janus.modules.reliability.adapter.in.schedule;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.shared.infrastructure.properties.EventProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@ApplicationScoped
@RequiredArgsConstructor
public class OutboxJobs {

    private static final Duration PAUSE = Duration.ofSeconds(30);

    private final EventProperties properties;
    private final IPublishEventsUseCase publishEvents;
    private final Clock clock;

    private volatile Instant pausedUntil = Instant.MIN;

    @Scheduled(identity = "publish-events", every = "{janus.jobs.publish-events-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void publish() {
        if (!properties.enabled() || clock.instant().isBefore(pausedUntil)) {
            return;
        }

        Published published;
        do {
            published = publishEvents.execute();
        } while (published == Published.SOME);

        if (published == Published.STUCK) {
            pausedUntil = clock.instant().plus(PAUSE);
        }
    }
}
