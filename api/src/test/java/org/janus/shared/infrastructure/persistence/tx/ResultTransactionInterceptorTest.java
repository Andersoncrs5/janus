package org.janus.shared.infrastructure.persistence.tx;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.interceptor.InvocationContext;
import jakarta.transaction.Status;
import jakarta.transaction.SystemException;
import jakarta.transaction.TransactionManager;
import org.janus.shared.domain.exception.LostTransactionException;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.persistence.jdbc.DatabaseRetries;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ResultTransactionInterceptor")
class ResultTransactionInterceptorTest {

    private static final Method METHOD = method();
    private static final ResultTransaction KEEPING = METHOD.getAnnotation(ResultTransaction.class);

    @Mock
    TransactionManager transactions;

    @Mock
    InvocationContext call;

    @Mock
    Pause pause;

    @Captor
    ArgumentCaptor<Duration> waiting;

    ResultTransactionInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new ResultTransactionInterceptor();
        interceptor.transactionManager = transactions;
        interceptor.retries = new DatabaseRetries(null, pause, new SimpleMeterRegistry());
    }

    @ResultTransaction(keepsRefusals = true)
    private static Method method() {
        try {
            return ResultTransactionInterceptorTest.class.getDeclaredMethod("method");
        } catch (NoSuchMethodException problem) {
            throw new AssertionError(problem);
        }
    }

    static Stream<Throwable> problems() {
        return Stream.of(new IllegalStateException("exception"), new AssertionError("error"),
                new UnavailableException("no database", null));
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

        @Test
        @DisplayName("keeps what a refusal changed when the call asks for it")
        void keepsRefusal() throws Exception {
            Result<String> failure = Result.conflict("used before");
            when(call.proceed()).thenReturn(failure);
            when(call.getInterceptorBinding(ResultTransaction.class)).thenReturn(KEEPING);

            assertThat(interceptor.invoke(call)).isSameAs(failure);

            InOrder order = inOrder(transactions, call);
            order.verify(transactions).begin();
            order.verify(call).proceed();
            order.verify(transactions).commit();
            verify(transactions, never()).rollback();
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

        @Test
        @DisplayName("runs again what the database gave up for another transaction, after a pause")
        void runsAgain() throws Exception {
            when(call.getMethod()).thenReturn(METHOD);
            when(call.proceed())
                    .thenThrow(new LostTransactionException("deadlock", null))
                    .thenReturn(Result.ok("done"));

            assertThat(interceptor.invoke(call)).asInstanceOf(type(Result.class)).returns("done", Result::getData);

            InOrder order = inOrder(transactions, call, pause);
            order.verify(transactions).begin();
            order.verify(call).proceed();
            order.verify(transactions).rollback();
            order.verify(pause).last(waiting.capture());
            order.verify(transactions).begin();
            order.verify(call).proceed();
            order.verify(transactions).commit();
            assertThat(waiting.getValue()).isBetween(Duration.ofMillis(10), Duration.ofMillis(60));
        }

        @Test
        @DisplayName("gives up when it does not get better")
        void givesUp() throws Exception {
            when(call.getMethod()).thenReturn(METHOD);
            LostTransactionException problem = new LostTransactionException("deadlock", null);
            when(call.proceed()).thenThrow(problem);

            assertThatThrownBy(() -> interceptor.invoke(call)).isSameAs(problem);

            verify(call, times(3)).proceed();
            verify(transactions, times(3)).rollback();
            verify(transactions, never()).commit();
        }

        @Test
        @DisplayName("says what went wrong first when it cannot even roll back")
        void brokenRollback() throws Exception {
            IllegalStateException problem = new IllegalStateException("The connection broke");
            SystemException another = new SystemException("Nothing to roll back");
            when(call.proceed()).thenThrow(problem);
            doThrow(another).when(transactions).rollback();

            assertThatThrownBy(() -> interceptor.invoke(call)).isSameAs(problem).hasSuppressedException(another);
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

        @Test
        @DisplayName("does not run a part of a transaction again")
        void onlyAll() throws Exception {
            LostTransactionException problem = new LostTransactionException("deadlock", null);
            when(call.proceed()).thenThrow(problem);

            assertThatThrownBy(() -> interceptor.invoke(call)).isSameAs(problem);

            verify(call).proceed();
            verifyNoInteractions(pause);
        }
    }
}
