package org.janus.shared.infrastructure.persistence.tx;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionManager;
import org.janus.shared.domain.result.Result;

/**
 * Joins the current transaction or starts one. The call that started it commits, unless it returned a failure
 * or something was thrown.
 */
@ResultTransaction
@Interceptor
@Priority(Interceptor.Priority.APPLICATION + 10)
public class ResultTransactionInterceptor {

    @Inject
    TransactionManager transactionManager;

    @AroundInvoke
    public Object invoke(InvocationContext context) throws Exception {
        return transactionManager.getStatus() == Status.STATUS_NO_TRANSACTION ? start(context) : join(context);
    }

    private Object start(InvocationContext context) throws Exception {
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
        if (returned instanceof Result<?> result && result.isFailure()) {
            transactionManager.rollback();
        } else {
            transactionManager.commit();
        }
        return returned;
    }

    private Object join(InvocationContext context) throws Exception {
        try {
            return context.proceed();
        } catch (Throwable problem) {
            transactionManager.setRollbackOnly();
            throw problem;
        }
    }
}
