package org.janus.modules.reliability.adapter.out.messaging;

import io.quarkus.kafka.client.runtime.KafkaAdminClient;
import io.smallrye.health.api.Wellness;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;
import org.janus.shared.infrastructure.properties.EventProperties;
import org.janus.shared.infrastructure.properties.NotifyProperties;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * The events wait in the database while Kafka is out, so this says nothing about whether Janus is ready.
 */
@Slf4j
@Wellness
@ApplicationScoped
class KafkaHealth implements HealthCheck {

    private static final Duration PATIENCE = Duration.ofSeconds(2);

    private final Instance<KafkaAdminClient> kafka;
    private final boolean isUsed;

    @Inject
    KafkaHealth(Instance<KafkaAdminClient> kafka, EventProperties events, NotifyProperties notify,
                @ConfigProperty(name = "mp.messaging.incoming.commands.enabled") boolean commands) {
        this(kafka, events.enabled() || notify.enabled() || commands);
    }

    KafkaHealth(Instance<KafkaAdminClient> kafka, boolean isUsed) {
        this.kafka = kafka;
        this.isUsed = isUsed;
    }

    @Override
    public HealthCheckResponse call() {
        HealthCheckResponseBuilder health = HealthCheckResponse.named("Kafka");
        if (!isUsed) {
            return health.up().withData("state", "Not used").build();
        }
        try {
            int brokers = kafka.get().getCluster().nodes().get(PATIENCE.toMillis(), TimeUnit.MILLISECONDS).size();
            return health.up().withData("state", "Carries the messages").withData("brokers", brokers).build();
        } catch (InterruptedException problem) {
            Thread.currentThread().interrupt();
            return down(health, problem);
        } catch (ExecutionException | TimeoutException | RuntimeException problem) {
            return down(health, problem);
        }
    }

    private static HealthCheckResponse down(HealthCheckResponseBuilder health, Exception problem) {
        log.debug("Kafka does not answer: {}", String.valueOf(problem));
        return health.down().withData("state", "Does not answer. The messages wait in the database").build();
    }
}
