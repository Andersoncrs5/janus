package org.janus.shared.infrastructure.persistence.tx;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.List;

/**
 * Lets only one transaction at a time, among all the instances of the application, do a piece of work.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AdvisoryLock {

    private static final String ACQUIRE = "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))";
    private static final String TRY = "SELECT pg_try_advisory_xact_lock(hashtextextended(?, 0))";

    private final JdbcExecutor jdbc;

    /**
     * Waits for the lock, which the current transaction then keeps until it ends.
     */
    @Transactional(Transactional.TxType.MANDATORY)
    public void acquire(String name) {
        jdbc.list(new SqlStatement(ACQUIRE, List.of(name)), rs -> name);
    }

    /**
     * Takes the lock until the current transaction ends, unless another one has it.
     */
    @Transactional(Transactional.TxType.MANDATORY)
    public boolean tryAcquire(String name) {
        return jdbc.exists(new SqlStatement(TRY, List.of(name)));
    }
}
