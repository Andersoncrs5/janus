package org.janus.shared.infrastructure.limits;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.arc.InjectableInstance;
import io.quarkus.redis.datasource.ReactiveRedisDataSource;
import io.smallrye.faulttolerance.api.CircuitBreakerState;
import io.smallrye.faulttolerance.api.Guard;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.util.TypeLiteral;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.microprofile.faulttolerance.exceptions.CircuitBreakerOpenException;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.infrastructure.properties.RequestLimitProperties;

import java.time.temporal.ChronoUnit;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Counts requests: in Redis for all instances together, when there is one, and otherwise in the memory of this one.
 * <p>
 * A Redis that is slow or out never stops a request, and costs it a moment at most. It gets one more chance, and a
 * pause when it goes on like that. Meanwhile each instance counts for itself.
 */
@Slf4j
@ApplicationScoped
public class RequestCounter {

    private static final TypeLiteral<CompletionStage<RequestUsage>> USAGE = new TypeLiteral<>() {
    };

    /**
     * How many of the last requests say whether Redis works. It does not when half of them fail.
     */
    private static final int LAST_REQUESTS = 20;
    private static final double TOO_MANY_FAILURES = 0.5;

    private final MemoryCounts memory;
    private final RequestLimitProperties.Shared settings;
    private final Counter fallbacks;

    @Nullable
    private final RedisCounts redis;

    @Nullable
    private final Guard guard;

    @Inject
    public RequestCounter(MemoryCounts memory, InjectableInstance<ReactiveRedisDataSource> redis,
                          RequestLimitProperties properties, MeterRegistry meters) {
        this(memory, redis.getHandle().getBean().isActive()
                ? new RedisCounts(redis.get(), properties.shared().prefix()) : null, properties, meters);
    }

    RequestCounter(MemoryCounts memory, @Nullable RedisCounts redis, RequestLimitProperties properties,
                   MeterRegistry meters) {
        this.memory = memory;
        this.redis = redis;
        this.settings = properties.shared();
        this.guard = redis == null ? null : guard();
        this.fallbacks = Counter.builder("janus.rate-limit.fallbacks").register(meters);
        log.info(redis == null
                ? "Each instance counts the requests of its clients for itself"
                : "Redis counts the requests of the clients, for all instances together");
    }

    /**
     * @param name of the limit
     * @param who  has it
     * @return what is left, which is there at once when nobody has to ask Redis. It never fails
     */
    public CompletionStage<RequestUsage> count(String name, String who, RateLimit limit) {
        if (redis == null || guard == null) {
            return CompletableFuture.completedStage(memory.count(name, who, limit));
        }
        return askRedis(redis, guard, name, who, limit).exceptionally(problem -> {
            fallbacks.increment();
            log.debug("Redis did not count a request: {}", String.valueOf(problem));
            return memory.count(name, who, limit);
        });
    }

    /**
     * @return whether all instances count together, or would do so if Redis worked
     */
    boolean isShared() {
        return redis != null;
    }

    /**
     * Does not wait for longer than a request does.
     */
    boolean reachesRedis() {
        if (redis == null) {
            return false;
        }
        try {
            redis.ping().await().atMost(settings.timeout());
            return true;
        } catch (RuntimeException problem) {
            log.debug("Redis does not answer: {}", String.valueOf(problem));
            return false;
        }
    }

    private static CompletionStage<RequestUsage> askRedis(
            RedisCounts redis, Guard guard, String name, String who, RateLimit limit) {
        try {
            return guard.call(() -> redis.count(name, who, limit).subscribeAsCompletionStage(), USAGE);
        } catch (Exception problem) {
            return CompletableFuture.failedStage(problem);
        }
    }

    /**
     * A request whose answer got lost may count twice, which is better than not at all.
     */
    private Guard guard() {
        return Guard.create()
                .withDescription("limits in Redis")
                .withTimeout().duration(settings.timeout().toMillis(), ChronoUnit.MILLIS).done()
                .withCircuitBreaker()
                .requestVolumeThreshold(LAST_REQUESTS)
                .failureRatio(TOO_MANY_FAILURES)
                .delay(settings.pause().toMillis(), ChronoUnit.MILLIS)
                .onStateChange(this::tell)
                .done()
                .withRetry()
                .maxRetries(settings.retries())
                .delay(5, ChronoUnit.MILLIS)
                .jitter(5, ChronoUnit.MILLIS)
                .abortOn(CircuitBreakerOpenException.class)
                .done()
                .build();
    }

    private void tell(CircuitBreakerState state) {
        switch (state) {
            case OPEN -> log.warn("Redis does not count the requests, and gets a pause of {}. Each instance counts for "
                    + "itself meanwhile", settings.pause());
            case HALF_OPEN -> log.debug("The pause of Redis is over");
            case CLOSED -> log.info("Redis counts the requests again");
        }
    }
}
