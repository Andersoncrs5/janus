package org.janus.shared.infrastructure.persistence.jdbc;

import io.agroal.api.AgroalDataSource;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionSynchronizationRegistry;
import org.janus.shared.domain.exception.LostConnectionException;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.util.List;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("JdbcExecutor when it loses the connection")
class JdbcExecutorRetriesTest {

    private static final SqlStatement READ = new SqlStatement("SELECT 1", List.of());
    private static final SqlStatement WRITE = new SqlStatement("INSERT INTO t DEFAULT VALUES RETURNING id", List.of());

    @Mock
    DataSource dataSource;

    @Mock
    TransactionSynchronizationRegistry transactions;

    @Mock
    Pause pause;

    @Mock
    AgroalDataSource pool;

    JdbcExecutor jdbc;

    @BeforeEach
    void setUp() throws Exception {
        jdbc = new JdbcExecutor(dataSource, transactions,
                new DatabaseRetries(pool, pause, new SimpleMeterRegistry()));
        when(dataSource.getConnection()).thenThrow(new SQLException("gone", "08006"));
    }

    private void fails(SqlStatement statement) {
        assertThatThrownBy(() -> jdbc.first(statement, rs -> true)).isInstanceOf(LostConnectionException.class);
    }

    @Test
    @DisplayName("reads again")
    void read() throws Exception {
        when(transactions.getTransactionStatus()).thenReturn(Status.STATUS_NO_TRANSACTION);

        fails(READ);

        verify(dataSource, times(3)).getConnection();
    }

    @Test
    @DisplayName("leaves it to the transaction, which has to start from its beginning")
    void inTransaction() throws Exception {
        when(transactions.getTransactionStatus()).thenReturn(Status.STATUS_ACTIVE);

        fails(READ);

        verify(dataSource).getConnection();
        verifyNoInteractions(pause);
    }

    @Test
    @DisplayName("does not write again, because nobody knows whether the first one counts")
    void write() throws Exception {
        fails(WRITE);

        verify(dataSource).getConnection();
        verifyNoInteractions(pause);
    }
}
