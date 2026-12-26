package org.janus.shared.infrastructure.limits;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.mutiny.Uni;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.infrastructure.properties.RequestLimitProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@QuarkusTest
@Tag("integration")
@DisplayName("RequestCounter")
class RequestCounterTest {

    private static final RateLimit LIMIT = new RateLimit(10, Duration.ofMinutes(1));

    /**
     * What Redis says, which nobody can mistake for what this instance counted.
     */
    private static final RequestUsage IN_REDIS =
            new RequestUsage("test", LIMIT, 3, Duration.ofSeconds(42), Duration.ZERO);

    private final MeterRegistry meters = new SimpleMeterRegistry();
    private final RedisCounts redis = mock();

    private RequestCounter counter(RedisCounts redis) {
        return new RequestCounter(new MemoryCounts(new TestClock()), redis,
                ConfigMappings.of(RequestLimitProperties.class, Map.of(
                        "janus.rate-limits.address.limit", "1",
                        "janus.rate-limits.sign-in.limit", "1",
                        "janus.rate-limits.caller.limit", "1",
                        "janus.rate-limits.shared.timeout", "PT0.05S",
                        "janus.rate-limits.shared.pause", "PT0.3S")), meters);
    }

    private static RequestUsage count(RequestCounter counter) {
        return counter.count("test", "ana", LIMIT).toCompletableFuture().orTimeout(5, SECONDS).join();
    }

    /**
     * @return how often somebody asked Redis
     */
    private AtomicInteger redisAnswers(Uni<RequestUsage> answer) {
        AtomicInteger asked = new AtomicInteger();
        when(redis.count("test", "ana", LIMIT)).thenAnswer(_ -> {
            asked.incrementAndGet();
            return answer;
        });
        return asked;
    }

    private double fallbacks() {
        return meters.counter("janus.rate-limit.fallbacks").count();
    }

    @Test
    @DisplayName("counts in memory without Redis, and has the answer at once")
    void alone() {
        RequestCounter counter = counter(null);

        assertThat(counter.count("test", "ana", LIMIT).toCompletableFuture())
                .isCompletedWithValueMatching(usage -> usage.remaining() == 9);
        assertThat(count(counter).remaining()).isEqualTo(8);
        assertThat(fallbacks()).isZero();
    }

    @Test
    @DisplayName("says what Redis says when there is one")
    void together() {
        redisAnswers(Uni.createFrom().item(IN_REDIS));

        assertThat(count(counter(redis))).isSameAs(IN_REDIS);

        verify(redis).count("test", "ana", LIMIT);
        assertThat(fallbacks()).isZero();
    }

    @Test
    @DisplayName("asks once more when the connection broke, which is how a new Redis takes over")
    void retries() {
        when(redis.count("test", "ana", LIMIT))
                .thenReturn(Uni.createFrom().failure(new IOException("Connection closed")))
                .thenReturn(Uni.createFrom().item(IN_REDIS));

        assertThat(count(counter(redis))).isSameAs(IN_REDIS);

        assertThat(fallbacks()).isZero();
    }

    @Test
    @DisplayName("does not wait for a Redis that does not answer, and counts in memory meanwhile")
    void hangs() {
        AtomicInteger asked = redisAnswers(Uni.createFrom().nothing());
        RequestCounter counter = counter(redis);

        long start = System.nanoTime();
        assertThat(count(counter).remaining()).isEqualTo(9);
        assertThat(count(counter).remaining()).isEqualTo(8);

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
        assertThat(asked).hasValue(4);
        assertThat(fallbacks()).isEqualTo(2);
    }

    @Test
    @DisplayName("still refuses who sends too much while Redis is out")
    void limitsWithoutRedis() {
        redisAnswers(Uni.createFrom().failure(new IOException("Connection refused")));
        RequestCounter counter = counter(redis);

        for (int i = 0; i < 10; i++) {
            assertThat(count(counter).isAllowed()).isTrue();
        }

        assertThat(count(counter).isAllowed()).isFalse();
    }

    @Test
    @DisplayName("gives a broken Redis a pause, and goes back to it as soon as it works")
    void pause() {
        AtomicInteger asked = redisAnswers(Uni.createFrom().failure(new IOException("Connection refused")));
        RequestCounter counter = counter(redis);

        for (int i = 0; i < 50; i++) {
            count(counter);
        }

        assertThat(asked).hasValue(20);
        assertThat(fallbacks()).isEqualTo(50);

        redisAnswers(Uni.createFrom().item(IN_REDIS));
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(count(counter)).isSameAs(IN_REDIS));
    }

    @Test
    @DisplayName("counts in memory when the client of Redis itself fails")
    void clientFails() {
        when(redis.count("test", "ana", LIMIT)).thenThrow(new IllegalStateException("The pool is closed"));

        assertThat(count(counter(redis)).remaining()).isEqualTo(9);
    }

    static Stream<Arguments> redis() {
        return Stream.of(
                argumentSet("answers", Uni.createFrom().voidItem(), true),
                argumentSet("refuses", Uni.createFrom().failure(new IOException("Connection refused")), false),
                argumentSet("does not answer in time", Uni.createFrom().nothing(), false));
    }

    @ParameterizedTest
    @MethodSource("redis")
    @DisplayName("knows whether Redis works when it ")
    void reachesRedis(Uni<Void> answer, boolean works) {
        when(redis.ping()).thenReturn(answer);

        assertThat(counter(redis))
                .returns(true, RequestCounter::isShared)
                .returns(works, RequestCounter::reachesRedis);
    }

    @Test
    @DisplayName("does not reach a Redis that nobody gave it")
    void noRedis() {
        assertThat(counter(null))
                .returns(false, RequestCounter::isShared)
                .returns(false, RequestCounter::reachesRedis);
    }
}
