package org.janus.shared.infrastructure.limits;

import io.quarkus.redis.datasource.ReactiveRedisDataSource;
import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.redis.client.Response;
import org.janus.shared.domain.throttle.RateLimit;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Counts requests in Redis, for all instances together and in the same way as {@link MemoryCounts}. Redis does the
 * whole count in one step, so requests that come together to different instances do not get through together.
 */
class RedisCounts {

    private static final String SCRIPT = read("/redis/count-request.lua");
    private static final String DIGEST = digestOf(SCRIPT);
    private static final String UNKNOWN_SCRIPT = "NOSCRIPT";

    private final ReactiveRedisDataSource redis;
    private final String prefix;

    /**
     * @param prefix how all keys start, so that others may use the same Redis
     */
    RedisCounts(ReactiveRedisDataSource redis, String prefix) {
        this.redis = redis;
        this.prefix = prefix;
    }

    Uni<RequestUsage> count(String name, String who, RateLimit limit) {
        String key = prefix + name + ":" + who;
        String window = String.valueOf(microsOf(limit.window()));
        String share = String.valueOf(microsOf(limit.window()) / limit.limit());
        return redis.execute("EVALSHA", DIGEST, "1", key, window, share)
                .onFailure(RedisCounts::doesNotKnowTheScript)
                .recoverWithUni(() -> redis.execute("EVAL", SCRIPT, "1", key, window, share))
                .map(answer -> RequestUsage.of(name, limit, waitIn(answer, 0), waitIn(answer, 1)));
    }

    /**
     * Fails when Redis does not answer.
     */
    Uni<Void> ping() {
        return redis.execute("PING").replaceWithVoid();
    }

    /**
     * Redis forgets the scripts when it starts again.
     */
    private static boolean doesNotKnowTheScript(Throwable problem) {
        return String.valueOf(problem.getMessage()).startsWith(UNKNOWN_SCRIPT);
    }

    private static Duration waitIn(Response answer, int index) {
        return Duration.of(answer.get(index).toLong(), ChronoUnit.MICROS);
    }

    private static long microsOf(Duration duration) {
        return duration.toNanos() / 1000;
    }

    private static String read(String resource) {
        try (InputStream script = Objects.requireNonNull(RedisCounts.class.getResourceAsStream(resource))) {
            return new String(script.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Redis wants a SHA-1 here. It only names the script.
     */
    private static String digestOf(String script) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest(script.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
