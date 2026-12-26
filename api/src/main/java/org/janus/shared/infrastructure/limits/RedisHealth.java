package org.janus.shared.infrastructure.limits;

import io.smallrye.health.api.Wellness;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;

/**
 * Janus also works without Redis, so this says nothing about whether it is ready.
 */
@Wellness
@ApplicationScoped
class RedisHealth implements HealthCheck {

    private final RequestCounter counter;

    RedisHealth(RequestCounter counter) {
        this.counter = counter;
    }

    @Override
    public HealthCheckResponse call() {
        boolean together = counter.isShared() && counter.reachesRedis();
        return HealthCheckResponse.named("Redis")
                .status(together || !counter.isShared())
                .withData("state", together
                        ? "Counts requests for all instances together"
                        : "Each instance counts requests for itself")
                .build();
    }
}
