package org.janus.shared.infrastructure.persistence.jdbc;

import io.agroal.api.AgroalDataSource;
import io.agroal.api.AgroalDataSource.FlushMode;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.janus.shared.domain.exception.LostConnectionException;
import org.janus.shared.domain.exception.LostTransactionException;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.infrastructure.background.Pause;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import java.time.Duration;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("DatabaseRetries")
class DatabaseRetriesTest {

    @Mock
    AgroalDataSource pool;

    @Mock
    Pause pause;

    @Mock
    Supplier<String> work;

    @Captor
    ArgumentCaptor<Duration> waiting;

    MeterRegistry meters = new SimpleMeterRegistry();
    DatabaseRetries retries;

    @BeforeEach
    void setUp() {
        retries = new DatabaseRetries(pool, pause, meters);
    }

    private String run() {
        return retries.run(work::get, () -> "The work");
    }

    private double count(String reason) {
        return meters.counter("janus.database.retries", "reason", reason).count();
    }

    @Test
    @DisplayName("does nothing about work that ends well")
    void fine() {
        when(work.get()).thenReturn("done");

        assertThat(run()).isEqualTo("done");

        verify(work).get();
        verifyNoInteractions(pause, pool);
    }

    @Test
    @DisplayName("runs again soon what the database gave up for another transaction")
    void conflict() {
        when(work.get()).thenThrow(new LostTransactionException("deadlock", null)).thenReturn("done");

        assertThat(run()).isEqualTo("done");

        verify(pause).last(waiting.capture());
        assertThat(waiting.getValue()).isBetween(Duration.ofMillis(10), Duration.ofMillis(60));
        verifyNoInteractions(pool);
        assertThat(count("conflict")).isEqualTo(1);
    }

    @Test
    @DisplayName("throws away the broken connections before it runs again what lost one, and waits for longer")
    void connection() {
        when(work.get()).thenThrow(new LostConnectionException("gone", null))
                .thenThrow(new LostConnectionException("gone", null)).thenReturn("done");

        assertThat(run()).isEqualTo("done");

        InOrder order = inOrder(work, pool, pause);
        order.verify(work).get();
        order.verify(pool).flush(FlushMode.INVALID);
        order.verify(pause).last(waiting.capture());
        order.verify(work).get();
        order.verify(pool).flush(FlushMode.INVALID);
        order.verify(pause).last(waiting.capture());
        order.verify(work).get();
        assertThat(waiting.getAllValues()).satisfiesExactly(
                first -> assertThat(first).isBetween(Duration.ofMillis(200), Duration.ofMillis(250)),
                second -> assertThat(second).isBetween(Duration.ofMillis(400), Duration.ofMillis(500)));
        assertThat(count("connection")).isEqualTo(2);
    }

    static Stream<LostTransactionException> lost() {
        return Stream.of(new LostTransactionException("deadlock", null), new LostConnectionException("gone", null));
    }

    @ParameterizedTest
    @MethodSource("lost")
    @DisplayName("gives up after the third attempt, and says why")
    void givesUp(LostTransactionException problem) {
        when(work.get()).thenThrow(problem);

        assertThatThrownBy(this::run).isSameAs(problem);

        verify(work, times(3)).get();
        verify(pause, times(2)).last(any());
    }

    static Stream<RuntimeException> others() {
        return Stream.of(new UnavailableException("The pool has no connection left", null),
                new IllegalStateException("A mistake"));
    }

    @ParameterizedTest
    @MethodSource("others")
    @DisplayName("does not try again what would only make it worse, or what stays wrong")
    void once(RuntimeException problem) {
        when(work.get()).thenThrow(problem);

        assertThatThrownBy(this::run).isSameAs(problem);

        verify(work).get();
        verifyNoInteractions(pause, pool);
    }
}
