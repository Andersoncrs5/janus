package org.janus.shared.infrastructure.persistence;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.domain.throttle.ThrottlePolicy;
import org.janus.shared.domain.throttle.ThrottleState;
import org.janus.shared.infrastructure.persistence.housekeeping.HasOldRows;
import org.janus.shared.infrastructure.persistence.housekeeping.OldRows;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Keeps the attempts in the database, where every instance of the application sees them.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ThrottleJdbc implements Throttle, HasOldRows {

    /**
     * Changes nothing in a row that exists, but keeps the others waiting until this attempt is counted.
     */
    private static final String LOCK = """
            INSERT INTO throttles (key, attempts, blocked_until, forget_at)
            VALUES (?, 0, ?, ?)
            ON CONFLICT (key) DO UPDATE SET key = EXCLUDED.key
            RETURNING attempts, blocked_until, forget_at
            """;
    private static final String UPDATE =
            "UPDATE throttles SET attempts = ?, blocked_until = ?, forget_at = ? WHERE key = ?";
    private static final String REFUND =
            "UPDATE throttles SET attempts = GREATEST(attempts - 1, 0), blocked_until = ? WHERE key = ?";
    private static final String CLEAR = "DELETE FROM throttles WHERE key = ?";

    private final JdbcExecutor jdbc;
    private final Clock clock;
    private final MeterRegistry meters;

    @Override
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Optional<Duration> attempt(String action, String subject, ThrottlePolicy policy) {
        String key = key(action, subject);
        OffsetDateTime now = OffsetDateTime.now(clock);
        SqlStatement lock = new SqlStatement(LOCK, List.of(key, ThrottleState.NOT_BLOCKED, now));
        ThrottleState state = jdbc.first(lock, rs -> new ThrottleState(
                rs.getInt("attempts"),
                rs.getObject("blocked_until", OffsetDateTime.class),
                rs.getObject("forget_at", OffsetDateTime.class))).orElseThrow();
        if (state.blockedUntil().isAfter(now)) {
            meters.counter("janus.throttled", "action", action).increment();
            return Optional.of(Duration.between(now, state.blockedUntil()));
        }
        ThrottleState next = policy.next(state, now);
        jdbc.execute(new SqlStatement(UPDATE,
                List.of(next.attempts(), next.blockedUntil(), next.forgetAt(), key)));
        return Optional.empty();
    }

    @Override
    public void refund(String action, String subject) {
        jdbc.execute(new SqlStatement(REFUND, List.of(ThrottleState.NOT_BLOCKED, key(action, subject))));
    }

    @Override
    public void clear(String action, String subject) {
        jdbc.execute(new SqlStatement(CLEAR, List.of(key(action, subject))));
    }

    private static String key(String action, String subject) {
        return SecretTokens.hash(action + ":" + subject);
    }

    @Override
    public OldRows oldRows() {
        return new OldRows("throttles", "forget_at", Duration.ZERO);
    }
}
