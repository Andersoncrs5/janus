package org.janus.shared.infrastructure.persistence.jdbc;

import org.janus.shared.domain.exception.DataAccessException;
import org.janus.shared.domain.exception.ImpossibleTextException;
import org.janus.shared.domain.exception.LostConnectionException;
import org.janus.shared.domain.exception.LostTransactionException;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.SQLException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("SqlExceptionTranslator")
class SqlExceptionTranslatorTest {

    private static final SqlStatement STATEMENT = new SqlStatement("SELECT 1", List.of());

    @ParameterizedTest
    @CsvSource({
            "53300, there are too many connections",
            "57014, the statement took too long",
            "55P03, somebody else holds the row for too long",
            ", the pool has no connection left",
    })
    @DisplayName("says that it may work in a moment when ")
    void unavailable(String state, String reason) {
        SQLException problem = new SQLException(reason, state);

        assertThat(SqlExceptionTranslator.translate(problem, STATEMENT))
                .isExactlyInstanceOf(UnavailableException.class)
                .hasMessage("The database does not answer")
                .hasCause(problem);
    }

    @ParameterizedTest
    @CsvSource({
            "08006, the connection broke",
            "08001, nobody answers at the address",
            "57P01, the server stops",
            "57P02, the server broke",
            "57P03, the server starts",
    })
    @DisplayName("says that another connection may work when ")
    void lostConnection(String state, String reason) {
        SQLException problem = new SQLException(reason, state);

        assertThat(SqlExceptionTranslator.translate(problem, STATEMENT))
                .isExactlyInstanceOf(LostConnectionException.class)
                .hasMessage("The connection to the database is lost")
                .hasCause(problem);
    }

    @ParameterizedTest
    @ValueSource(strings = {"40001", "40P01"})
    @DisplayName("knows the transactions that only have to run again")
    void lost(String state) {
        assertThat(SqlExceptionTranslator.translate(new SQLException("deadlock detected", state), STATEMENT))
                .isExactlyInstanceOf(LostTransactionException.class);
    }

    @Test
    @DisplayName("knows that a text was impossible, and not that a rule of the database was broken")
    void impossibleText() {
        SQLException problem = new SQLException("invalid byte sequence for encoding \"UTF8\": 0x00", "22021");

        assertThat(SqlExceptionTranslator.translate(problem, STATEMENT))
                .isExactlyInstanceOf(ImpossibleTextException.class)
                .hasCause(problem);
    }

    @Test
    @DisplayName("does not promise anything about a mistake in the statement")
    void mistake() {
        assertThat(SqlExceptionTranslator.translate(new SQLException("no such column", "42703"), STATEMENT))
                .isExactlyInstanceOf(DataAccessException.class)
                .hasMessage("Error executing: SELECT 1");
    }
}
