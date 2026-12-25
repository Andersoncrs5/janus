package org.janus.shared.infrastructure.persistence.tx;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionManager;
import lombok.extern.slf4j.Slf4j;
import org.janus.shared.domain.exception.LostTransactionException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.background.Pause;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Joins the current transaction or starts one. The call that started it commits, unless it returned a failure
 * or something was thrown. When the database gives it up in favour of another transaction, all of it runs again.
 */
@Slf4j
@ResultTransaction
@Interceptor
@Priority(Interceptor.Priority.APPLICATION + 10)
public class ResultTransactionInterceptor {

    private static final int ATTEMPTS = 3;
    private static final int SHORTEST_PAUSE = 10;
    private static final int PAUSE_STEP = 50;

    @Inject
    TransactionManager transactionManager;

    @Inject
    Pause pause;

    @AroundInvoke
    public Object invoke(InvocationContext context) throws Exception {
        return transactionManager.getStatus() == Status.STATUS_NO_TRANSACTION ? start(context) : join(context);
    }

    private Object start(InvocationContext context) throws Exception {
        for (int attempt = 1; true; attempt++) {
            try {
                return runOnce(context);
            } catch (LostTransactionException problem) {
                if (attempt == ATTEMPTS) {
                    throw problem;
                }
                log.info("The transaction of {} starts again: {}", context.getMethod(), problem.getMessage());
                pause.last(pauseAfter(attempt));
            }
        }
    }

    /**
     * By chance, so that the same two transactions do not meet again.
     */
    private static Duration pauseAfter(int attempt) {
        return Duration.ofMillis(SHORTEST_PAUSE + ThreadLocalRandom.current().nextInt(PAUSE_STEP * attempt));
    }

    @SuppressWarnings("checkstyle:IllegalCatch") // Whatever goes wrong, the transaction must not stay
    private Object runOnce(InvocationContext context) throws Exception {
        transactionManager.begin();
        Object returned;
        try {
            returned = context.proceed();
        } catch (Throwable problem) {
            if (transactionManager.getStatus() != Status.STATUS_NO_TRANSACTION) {
                transactionManager.rollback();
            }
            throw problem;
        }
        if (returned instanceof Result<?> result && result.isFailure() && !keepsRefusals(context)) {
            transactionManager.rollback();
        } else {
            transactionManager.commit();
        }
        return returned;
    }

    private static boolean keepsRefusals(InvocationContext context) {
        ResultTransaction transaction = context.getInterceptorBinding(ResultTransaction.class);
        return transaction != null && transaction.keepsRefusals();
    }

    @SuppressWarnings("checkstyle:IllegalCatch") // Whatever goes wrong, the transaction must not stay
    private Object join(InvocationContext context) throws Exception {
        try {
            return context.proceed();
        } catch (Throwable problem) {
            transactionManager.setRollbackOnly();
            throw problem;
        }
    }
}
