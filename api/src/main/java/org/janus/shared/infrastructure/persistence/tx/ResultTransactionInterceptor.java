package org.janus.shared.infrastructure.persistence.tx;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionManager;
import lombok.extern.slf4j.Slf4j;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.jdbc.DatabaseRetries;

import java.lang.reflect.Method;

/**
 * Joins the current transaction or starts one. The call that started it commits, unless it returned a failure
 * or something was thrown. When the database gives it up, or its connection breaks, all of it runs again.
 */
@Slf4j
@ResultTransaction
@Interceptor
@Priority(Interceptor.Priority.APPLICATION + 10)
public class ResultTransactionInterceptor {

    @Inject
    TransactionManager transactionManager;

    @Inject
    DatabaseRetries retries;

    @AroundInvoke
    public Object invoke(InvocationContext context) throws Exception {
        return transactionManager.getStatus() == Status.STATUS_NO_TRANSACTION
                ? retries.run(() -> runOnce(context), () -> nameOf(context.getMethod()))
                : join(context);
    }

    @SuppressWarnings("checkstyle:IllegalCatch") // Whatever goes wrong, the transaction must not stay
    private Object runOnce(InvocationContext context) throws Exception {
        transactionManager.begin();
        Object returned;
        try {
            returned = context.proceed();
        } catch (Throwable problem) {
            rollBack(problem);
            throw problem;
        }
        if (returned instanceof Result<?> result && result.isFailure() && !keepsRefusals(context)) {
            transactionManager.rollback();
        } else {
            transactionManager.commit();
        }
        return returned;
    }

    @SuppressWarnings("checkstyle:IllegalCatch") // The first problem says more than this one
    private void rollBack(Throwable problem) {
        try {
            if (transactionManager.getStatus() != Status.STATUS_NO_TRANSACTION) {
                transactionManager.rollback();
            }
        } catch (Exception another) {
            problem.addSuppressed(another);
        }
    }

    private static String nameOf(Method method) {
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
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
