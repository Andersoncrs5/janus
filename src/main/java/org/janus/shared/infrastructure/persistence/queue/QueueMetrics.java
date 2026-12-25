package org.janus.shared.infrastructure.persistence.queue;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.arc.All;
import io.quarkus.scheduler.Scheduled;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Looks at the queues now and then, and not when Prometheus asks, so that it never waits for the database.
 */
@ApplicationScoped
public class QueueMetrics {

    private record State(long size, double age) {
    }

    private final List<HasQueue> queues;
    private final JdbcExecutor jdbc;
    private final MeterRegistry meters;
    private final Clock clock;
    private final Map<String, State> states = new ConcurrentHashMap<>();

    QueueMetrics(@All List<HasQueue> queues, JdbcExecutor jdbc, MeterRegistry meters, Clock clock) {
        this.queues = queues;
        this.jdbc = jdbc;
        this.meters = meters;
        this.clock = clock;
    }

    @Scheduled(identity = "measure-queues", every = "{janus.jobs.measure-queues-every}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void measure() {
        for (HasQueue source : queues) {
            Queue queue = source.queue();
            State state = jdbc.first(queue.measure(), rs -> new State(
                    rs.getLong("size"), age(rs.getObject("oldest", OffsetDateTime.class)))).orElseThrow();
            if (states.put(queue.name(), state) == null) {
                publish(queue.name());
            }
        }
    }

    private double age(@Nullable OffsetDateTime oldest) {
        return oldest == null ? 0 : Math.max(0, Duration.between(oldest.toInstant(), clock.instant()).toSeconds());
    }

    private void publish(String queue) {
        Gauge.builder("janus.queue.size", states, all -> all.get(queue).size())
                .tag("queue", queue)
                .register(meters);
        Gauge.builder("janus.queue.age", states, all -> all.get(queue).age())
                .baseUnit("seconds")
                .tag("queue", queue)
                .register(meters);
    }
}
