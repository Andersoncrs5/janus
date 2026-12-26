package org.janus.shared.infrastructure.persistence.jdbc;

import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("A connection to the database")
class DatabaseLimitsTest {

    @Inject
    JdbcExecutor jdbc;

    private String setting(String name) {
        return jdbc.first(new SqlStatement("SHOW " + name, List.of()), rs -> rs.getString(1)).orElseThrow();
    }

    @Test
    @DisplayName("lets nothing take for ever")
    void timeouts() {
        assertThat(setting("statement_timeout")).isEqualTo("30s");
        assertThat(setting("lock_timeout")).isEqualTo("10s");
        assertThat(setting("idle_in_transaction_session_timeout")).isEqualTo("2min");
    }

    @Test
    @TestTransaction
    @DisplayName("gives up a statement that takes too long, and says that it may work later")
    void slowStatement() {
        jdbc.execute(new SqlStatement("SET LOCAL statement_timeout = '100ms'", List.of()));
        SqlStatement slow = new SqlStatement("SELECT pg_sleep(5)", List.of());

        assertThatThrownBy(() -> jdbc.first(slow, rs -> rs.getString(1))).isInstanceOf(UnavailableException.class);
    }
}
