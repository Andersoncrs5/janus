package org.janus.shared.infrastructure.limits;

import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.redis.datasource.ReactiveRedisDataSource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.ValidatableResponse;
import io.vertx.mutiny.redis.client.Response;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.support.BaseTest;
import org.janus.support.RedisProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.matchesPattern;

@QuarkusTest
@TestProfile(RedisProfile.class)
@Tag("integration")
@DisplayName("Limits that many instances share")
class SharedLimitsTest extends BaseTest {

    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final RateLimit TEN_A_MINUTE = new RateLimit(10, Duration.ofMinutes(1));

    @Inject
    ReactiveRedisDataSource redis;

    @Inject
    MeterRegistry meters;

    private final String who = UUID.randomUUID().toString();

    private RedisCounts instance() {
        return new RedisCounts(redis, "janus:test:");
    }

    private RequestUsage count(RedisCounts instance, RateLimit limit) {
        return instance.count("test", who, limit).await().atMost(PATIENCE);
    }

    private Response ask(String command, String... arguments) {
        return redis.execute(command, arguments).await().atMost(PATIENCE);
    }

    @Test
    @DisplayName("let as many through as one instance alone would, and tell who comes too often how long to wait")
    void burst() {
        RedisCounts one = instance();
        RedisCounts other = instance();

        assertThat(IntStream.range(0, 10).mapToObj(i -> count(i % 2 == 0 ? one : other, TEN_A_MINUTE)))
                .allMatch(RequestUsage::isAllowed)
                .extracting(RequestUsage::remaining)
                .containsExactly(9, 8, 7, 6, 5, 4, 3, 2, 1, 0);

        RequestUsage refused = count(one, TEN_A_MINUTE);
        assertThat(refused).returns(false, RequestUsage::isAllowed).returns(0, RequestUsage::remaining);
        assertThat(refused.retryIn()).isBetween(Duration.ofSeconds(1), Duration.ofSeconds(6));
        assertThat(refused.untilFull()).isBetween(Duration.ofSeconds(54), Duration.ofSeconds(60));
    }

    @Test
    @DisplayName("give the requests back little by little")
    void refill() {
        RateLimit fast = new RateLimit(2, Duration.ofSeconds(1));
        RedisCounts instance = instance();
        count(instance, fast);
        count(instance, fast);
        assertThat(count(instance, fast).isAllowed()).isFalse();

        await().pollInterval(Duration.ofMillis(100)).atMost(Duration.ofSeconds(3))
                .until(() -> count(instance, fast).isAllowed());

        assertThat(count(instance, fast).isAllowed()).isFalse();
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("are exact when all requests come at the same time to different instances")
    void sameTime() throws InterruptedException {
        RateLimit limit = new RateLimit(100, Duration.ofHours(1));
        RedisCounts one = instance();
        RedisCounts other = instance();
        AtomicInteger allowed = new AtomicInteger();

        try (ExecutorService executor = Executors.newFixedThreadPool(20)) {
            for (int i = 0; i < 300; i++) {
                RedisCounts instance = i % 2 == 0 ? one : other;
                executor.execute(() -> {
                    if (count(instance, limit).isAllowed()) {
                        allowed.incrementAndGet();
                    }
                });
            }
        }

        assertThat(allowed).hasValue(100);
    }

    @Test
    @DisplayName("go on after Redis started again and forgot the script")
    void forgottenScript() {
        RedisCounts instance = instance();
        count(instance, TEN_A_MINUTE);

        ask("SCRIPT", "FLUSH");

        assertThat(count(instance, TEN_A_MINUTE).remaining()).isEqualTo(8);
    }

    @Test
    @DisplayName("leave nothing in Redis for longer than they need it")
    void expires() {
        count(instance(), TEN_A_MINUTE);

        assertThat(ask("PTTL", "janus:test:test:" + who).toLong()).isBetween(1L, 6000L);
    }

    @Test
    @DisplayName("count the requests of the API, and of who logged in")
    void api() {
        String address = anyAddress();
        TokenResponse user = createUserHTTP();

        ValidatableResponse answer = given().header("X-Forwarded-For", address).auth().oauth2(user.token())
                .when().get("/v1/user/me").then().statusCode(200);

        answer.header("RateLimit", matchesPattern("\"address\";r=1199;t=1, \"caller\";r=2\\d;t=\\d+"));
        assertThat(ask("EXISTS", "janus:limits:caller:" + user.user().getId()).toLong())
                .as("the other count is of no use after some milliseconds, and gone").isEqualTo(1);
    }

    @Test
    @DisplayName("refuse who sends too much, whichever instance the requests came to before")
    void refuses() {
        String address = anyAddress();
        RateLimit signIn = new RateLimit(120, Duration.ofMinutes(1));
        RedisCounts another = new RedisCounts(redis, "janus:limits:");
        IntStream.range(0, 125).forEach(_ ->
                another.count("sign-in", address, signIn).await().atMost(PATIENCE));

        ValidatableResponse answer = null;
        for (int i = 0; i < 5; i++) {
            answer = given().header("X-Forwarded-For", address).contentType("application/json")
                    .when().post("/v1/auth/passkey/options").then();
        }

        answer.statusCode(429).header("Retry-After", "1").body("code", equalTo("too_many_requests"));
    }

    @Test
    @DisplayName("stop no request while Redis does not answer")
    void paused() {
        given().when().get("/.well-known/jwks.json").then().statusCode(200);
        double before = fallbacks();
        ask("CLIENT", "PAUSE", "2500", "ALL");

        given().header("X-Forwarded-For", anyAddress()).when().get("/.well-known/jwks.json").then().statusCode(200)
                .header("RateLimit", "\"address\";r=1199;t=1");

        assertThat(fallbacks()).isGreaterThan(before);
    }

    private double fallbacks() {
        return meters.counter("janus.rate-limit.fallbacks").count();
    }
}
