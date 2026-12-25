package org.janus.shared.infrastructure.persistence.housekeeping;

import org.janus.shared.domain.job.JobReport;
import org.janus.shared.domain.retention.Retention;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("HousekeepingJob")
class HousekeepingJobTest {

    private static final OldRows CODES = new OldRows("codes", "expires_at", Duration.ZERO);
    private static final OldRows FOREVER = new OldRows("letters", "died_at", new Retention(false, Duration.ZERO));
    private static final OldRows VISITS = new OldRows("visits", "created_at", Duration.ofDays(30));

    @Mock
    JdbcExecutor jdbc;

    @Captor
    ArgumentCaptor<SqlStatement> statements;

    TestClock clock = new TestClock();
    HousekeepingJob job;

    @BeforeEach
    void setUp() {
        job = new HousekeepingJob(List.of(() -> CODES, () -> FOREVER, () -> VISITS), jdbc, clock);
    }

    @Test
    @DisplayName("deletes what is older than each table keeps, some rows at a time, and nothing of what stays for ever")
    void deletesInBatches() {
        when(jdbc.execute(any())).thenReturn(5_000, 5_000, 12, 0);

        assertThat(job.run()).isEqualTo(JobReport.done("10012 old rows deleted"));

        verify(jdbc, times(4)).execute(statements.capture());
        SqlStatement codes = new SqlStatement(
                "DELETE FROM codes WHERE ctid = ANY (ARRAY(SELECT ctid FROM codes WHERE expires_at < ? LIMIT 5000))",
                List.of(clock.now()));
        SqlStatement visits = new SqlStatement(
                "DELETE FROM visits WHERE ctid = ANY (ARRAY(SELECT ctid FROM visits WHERE created_at < ? LIMIT 5000))",
                List.of(clock.now().minusDays(30)));
        assertThat(statements.getAllValues()).containsExactly(codes, codes, codes, visits);
    }

    @Test
    @DisplayName("goes on with the other tables when one fails")
    void isolatesFailures() {
        when(jdbc.execute(any())).thenThrow(new IllegalStateException("no such table")).thenReturn(1);

        assertThat(job.run()).isEqualTo(JobReport.failed("1 old rows deleted, but not the ones of codes"));

        InOrder order = inOrder(jdbc);
        order.verify(jdbc).execute(argThat(statement -> statement.sql().contains("codes")));
        order.verify(jdbc).execute(argThat(statement -> statement.sql().contains("visits")));
        order.verifyNoMoreInteractions();
    }
}
