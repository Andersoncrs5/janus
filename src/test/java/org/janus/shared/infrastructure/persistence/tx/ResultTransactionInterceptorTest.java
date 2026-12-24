package org.janus.shared.infrastructure.persistence.tx;

import jakarta.interceptor.InvocationContext;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionManager;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResultTransactionInterceptor")
class ResultTransactionInterceptorTest {

    @Mock
    TransactionManager transactions;

    @Mock
    InvocationContext call;

    @InjectMocks
    ResultTransactionInterceptor interceptor;

    static Stream<Throwable> problems() {
        return Stream.of(new IllegalStateException("exception"), new AssertionError("error"));
    }

    @Nested
    @DisplayName("without a transaction")
    class Outermost {

        @BeforeEach
        void noTransaction() throws Exception {
            when(transactions.getStatus()).thenReturn(Status.STATUS_NO_TRANSACTION, Status.STATUS_ACTIVE);
        }

        @ParameterizedTest
        @MethodSource("results")
        @DisplayName("commits when the call succeeds, even if it does not return a Result")
        void commitsSuccess(Object returned) throws Exception {
            when(call.proceed()).thenReturn(returned);

            assertThat(interceptor.invoke(call)).isSameAs(returned);

            InOrder order = inOrder(transactions, call);
            order.verify(transactions).begin();
            order.verify(call).proceed();
            order.verify(transactions).commit();
            verify(transactions, never()).rollback();
        }

        static Stream<Object> results() {
            return Stream.of(Result.ok("done"), "not a result");
        }

        @Test
        @DisplayName("rolls back when the call returns a failure")
        void rollsBackFailure() throws Exception {
            Result<String> failure = Result.conflict("taken");
            when(call.proceed()).thenReturn(failure);

            assertThat(interceptor.invoke(call)).isSameAs(failure);

            InOrder order = inOrder(transactions, call);
            order.verify(transactions).begin();
            order.verify(call).proceed();
            order.verify(transactions).rollback();
            verify(transactions, never()).commit();
        }

        @ParameterizedTest
        @MethodSource("org.janus.shared.infrastructure.persistence.tx.ResultTransactionInterceptorTest#problems")
        @DisplayName("rolls back and rethrows whatever the call throws")
        void rollsBackThrowable(Throwable problem) throws Exception {
            when(call.proceed()).thenThrow(problem);

            assertThatThrownBy(() -> interceptor.invoke(call)).isSameAs(problem);

            InOrder order = inOrder(transactions, call);
            order.verify(transactions).begin();
            order.verify(call).proceed();
            order.verify(transactions).rollback();
            verify(transactions, never()).commit();
        }
    }

    @Nested
    @DisplayName("inside a transaction")
    class Joined {

        @BeforeEach
        void activeTransaction() throws Exception {
            when(transactions.getStatus()).thenReturn(Status.STATUS_ACTIVE);
        }

        @Test
        @DisplayName("leaves the decision to whoever started it when the call returns")
        void leavesDecisionToOwner() throws Exception {
            Result<String> failure = Result.notFound("missing");
            when(call.proceed()).thenReturn(failure);

            assertThat(interceptor.invoke(call)).isSameAs(failure);

            verify(transactions).getStatus();
            verifyNoMoreInteractions(transactions);
        }

        @ParameterizedTest
        @MethodSource("org.janus.shared.infrastructure.persistence.tx.ResultTransactionInterceptorTest#problems")
        @DisplayName("forces the rollback when the call throws")
        void marksRollbackOnly(Throwable problem) throws Exception {
            when(call.proceed()).thenThrow(problem);

            assertThatThrownBy(() -> interceptor.invoke(call)).isSameAs(problem);

            verify(transactions).setRollbackOnly();
            verify(transactions, never()).begin();
            verify(transactions, never()).rollback();
        }
    }
}
