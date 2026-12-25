package org.janus.shared.infrastructure.persistence.jdbc;

import io.agroal.api.AgroalDataSource;
import io.agroal.api.AgroalDataSource.FlushMode;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.shared.domain.exception.LostConnectionException;
import org.janus.shared.domain.exception.LostTransactionException;
import org.janus.shared.infrastructure.background.Pause;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Runs again what the database gave up, or what lost its connection to it. Nothing else: when the database is only too
 * slow, more work would not help it.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class DatabaseRetries {

    private static final int ATTEMPTS = 3;
    private static final int SHORTEST_PAUSE = 10;
    private static final int PAUSE_STEP = 50;

    /**
     * Long enough for the pool to find out which of its connections still work.
     */
    private static final int PAUSE_FOR_A_CONNECTION = 200;

    private final AgroalDataSource pool;
    private final Pause pause;
    private final MeterRegistry meters;

    /**
     * @param work leaves nothing behind when it fails
     * @param name what the log calls it
     */
    public <T, E extends Exception> T run(Work<T, E> work, Supplier<String> name) throws E {
        for (int attempt = 1; true; attempt++) {
            try {
                return work.run();
            } catch (LostConnectionException problem) {
                startAgain("connection", attempt, problem, name);
                pool.flush(FlushMode.INVALID);
                pause.last(byChance(PAUSE_FOR_A_CONNECTION << (attempt - 1), PAUSE_STEP * attempt));
            } catch (LostTransactionException problem) {
                startAgain("conflict", attempt, problem, name);
                pause.last(byChance(SHORTEST_PAUSE, PAUSE_STEP * attempt));
            }
        }
    }

    private void startAgain(String reason, int attempt, LostTransactionException problem, Supplier<String> name) {
        if (attempt == ATTEMPTS) {
            throw problem;
        }
        log.info("{} starts again: {}", name.get(), problem.getMessage());
        meters.counter("janus.database.retries", "reason", reason).increment();
    }

    /**
     * So that what got in the way of each other does not meet again.
     */
    private static Duration byChance(int shortest, int more) {
        return Duration.ofMillis(shortest + ThreadLocalRandom.current().nextInt(more));
    }

    public interface Work<T, E extends Exception> {
        T run() throws E;
    }
}
