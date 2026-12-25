package org.janus.modules.reliability.adapter.in.schedule;

import io.quarkus.scheduler.Scheduled;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.Published;
import org.janus.modules.reliability.port.in.outbox.IPublishEventsUseCase;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.shared.infrastructure.properties.NotifyProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
@RequiredArgsConstructor
public class OutboxJobs {

    private static final Duration PAUSE = Duration.ofSeconds(30);

    private final EventProperties events;
    private final NotifyProperties notifications;
    private final IPublishEventsUseCase publishEvents;
    private final Clock clock;

    /**
     * The topics that had a problem, and when to try them again.
     */
    private final Map<String, Instant> paused = new ConcurrentHashMap<>();

    @Scheduled(identity = "publish-events", every = "{janus.jobs.publish-events-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void publish() {
        if (!events.enabled() && !notifications.enabled()) {
            return;
        }
        paused.values().removeIf(until -> !clock.instant().isBefore(until));

        Published published;
        do {
            published = publishEvents.execute(Set.copyOf(paused.keySet()));
            published.stuckTopics().forEach(topic -> paused.put(topic, clock.instant().plus(PAUSE)));
        } while (published.more());
    }
}
