package org.janus.shared.infrastructure.persistence;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("ThrottleJdbc")
class ThrottleJdbcTest {

    private static final String ACTION = "test";
    private static final RateLimit TWICE_A_MINUTE = new RateLimit(2, Duration.ofMinutes(1));

    @Inject
    JdbcExecutor jdbc;

    @Inject
    Throttle throttle;

    private final TestClock clock = new TestClock();
    private final String subject = UUID.randomUUID().toString();
    private final MeterRegistry meters = new SimpleMeterRegistry();
    private Throttle atTime;

    @BeforeEach
    void setUp() {
        atTime = new ThrottleJdbc(jdbc, clock, meters);
    }

    @Test
    @DisplayName("says how long to wait when there were too many attempts")
    void waits() {
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();
        clock.advance(Duration.ofSeconds(10));
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();

        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).contains(Duration.ofSeconds(50));
        clock.advance(Duration.ofSeconds(49));
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).contains(Duration.ofSeconds(1));
        clock.advance(Duration.ofSeconds(1));
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();
    }

    @Test
    @DisplayName("lets nobody wait for the clock of another instance, which is a little ahead")
    void clocksApart() {
        TestClock ahead = new TestClock();
        ahead.advance(Duration.ofMillis(3));
        Throttle otherInstance = new ThrottleJdbc(jdbc, ahead, meters);
        otherInstance.attempt(ACTION, subject, TWICE_A_MINUTE);

        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();
        otherInstance.refund(ACTION, subject);
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();
    }

    @Test
    @DisplayName("tells the metrics about the attempts that did not get through")
    void counted() {
        for (int attempt = 0; attempt < 5; attempt++) {
            atTime.attempt(ACTION, subject, TWICE_A_MINUTE);
        }

        assertThat(meters.get("janus.throttled").tag("action", ACTION).counter().count()).isEqualTo(3);
    }

    @Test
    @DisplayName("counts each action and each subject on its own")
    void separateCounts() {
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);

        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isPresent();
        assertThat(atTime.attempt("other", subject, TWICE_A_MINUTE)).isEmpty();
        assertThat(atTime.attempt(ACTION, "other " + subject, TWICE_A_MINUTE)).isEmpty();
    }

    @Test
    @DisplayName("takes back one attempt")
    void refunds() {
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);

        atTime.refund(ACTION, subject);

        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isPresent();
    }

    @Test
    @DisplayName("never takes back more attempts than there were")
    void refundsTooMuch() {
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);
        atTime.refund(ACTION, subject);
        atTime.refund(ACTION, subject);

        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isPresent();
    }

    @Test
    @DisplayName("forgets every attempt")
    void clears() {
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);

        atTime.clear(ACTION, subject);

        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();
        assertThat(atTime.attempt(ACTION, subject, TWICE_A_MINUTE)).isEmpty();
    }

    @RepeatedTest(5)
    @Tag("concurrency")
    @DisplayName("does not let attempts through because they come at the same time")
    void concurrentAttempts() throws Exception {
        RateLimit policy = new RateLimit(5, Duration.ofMinutes(1));
        List<Callable<Boolean>> attempts = Collections.nCopies(20,
                () -> throttle.attempt(ACTION, subject, policy).isEmpty());

        try (ExecutorService executor = Executors.newFixedThreadPool(10)) {
            long allowed = 0;
            for (Future<Boolean> attempt : executor.invokeAll(attempts)) {
                allowed += attempt.get() ? 1 : 0;
            }
            assertThat(allowed).isEqualTo(5);
        }
    }

    @Test
    @DisplayName("counts an attempt even when the work around it is undone")
    void survivesRollback() {
        QuarkusTransaction.begin();
        throttle.attempt(ACTION, subject, TWICE_A_MINUTE);
        throttle.attempt(ACTION, subject, TWICE_A_MINUTE);
        QuarkusTransaction.rollback();

        assertThat(throttle.attempt(ACTION, subject, TWICE_A_MINUTE)).isPresent();
    }

    @Test
    @DisplayName("does not keep who tried in clear")
    void hidesTheSubject() {
        atTime.attempt(ACTION, subject, TWICE_A_MINUTE);

        assertThat(jdbc.exists(new SqlStatement(
                "SELECT EXISTS (SELECT 1 FROM throttles WHERE key LIKE ?)", List.of("%" + subject + "%")))).isFalse();
        assertThat(jdbc.exists(new SqlStatement(
                "SELECT EXISTS (SELECT 1 FROM throttles WHERE key = ?)",
                List.of(SecretTokens.hash(ACTION + ":" + subject))))).isTrue();
    }
}
