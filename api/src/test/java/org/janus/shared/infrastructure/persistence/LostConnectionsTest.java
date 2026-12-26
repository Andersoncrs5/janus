package org.janus.shared.infrastructure.persistence;

import io.agroal.api.AgroalDataSource;
import io.agroal.api.configuration.AgroalConnectionFactoryConfiguration;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.ConfigProvider;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.shared.infrastructure.persistence.query.Update;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a restart of the database does: the pool still has its connections, and none of them works.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("When the connections to the database break")
class LostConnectionsTest extends BaseTest {

    private static final String BREAK_ALL = """
            SELECT count(pg_terminate_backend(pid)) FROM pg_stat_activity
            WHERE datname = current_database() AND usename = current_user AND pid <> pg_backend_pid()""";
    private static final SqlStatement BREAK_THIS_ONE =
            new SqlStatement("SELECT pg_terminate_backend(pg_backend_pid())", List.of());

    private static final SqlStatement SLOW = new SqlStatement("SELECT pg_sleep(0.3)", List.of());

    @Inject
    JdbcExecutor jdbc;

    @Inject
    AgroalDataSource pool;

    @Inject
    Writer writer;

    @ApplicationScoped
    static class Writer {

        @Inject
        JdbcExecutor jdbc;

        @ResultTransaction
        public Result<Void> describe(UUID role, String description, AtomicInteger attempts) {
            jdbc.execute(new Update("roles").set("description", description + attempts.incrementAndGet())
                    .where("id", role).toSql());
            if (attempts.get() == 1) {
                jdbc.first(BREAK_THIS_ONE, rs -> true);
            }
            return Result.ok(null);
        }
    }

    /**
     * Each of them needs a connection of its own.
     */
    private void openConnections(int howMany) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < howMany; i++) {
                executor.submit(() -> jdbc.first(SLOW, rs -> true));
            }
        }
    }

    /**
     * With a connection that is not of the pool, so that the pool has none left that works.
     */
    private int breakConnections() throws SQLException {
        AgroalConnectionFactoryConfiguration database =
                pool.getConfiguration().connectionPoolConfiguration().connectionFactoryConfiguration();
        try (Connection connection = DriverManager.getConnection(database.jdbcUrl(),
                ConfigProvider.getConfig().getValue("quarkus.datasource.username", String.class),
                ConfigProvider.getConfig().getValue("quarkus.datasource.password", String.class));
             ResultSet rs = connection.createStatement().executeQuery(BREAK_ALL)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    @RepeatedTest(3)
    @Tag("concurrency")
    @DisplayName("a read finds one that works, although more are broken than it tries")
    void reads() throws SQLException {
        UUID id = initRole().getId();
        openConnections(8);
        assertThat(breakConnections()).isGreaterThanOrEqualTo(8);

        assertThat(jdbc.count(new Select("roles").where("id", id).toCount())).isEqualTo(1);
        assertThat(jdbc.count(new Select("roles").where("id", id).toCount())).isEqualTo(1);

        roleRepository.deleteAllForceById(List.of(id));
    }

    @Test
    @DisplayName("a transaction starts again from its beginning, and nothing of the first attempt stays")
    void writes() {
        UUID id = initRole().getId();
        AtomicInteger attempts = new AtomicInteger();

        assertThat(writer.describe(id, "attempt ", attempts).isSuccess()).isTrue();

        assertThat(attempts).hasValue(2);
        assertThat(jdbc.first(new Select("roles").where("id", id).toSql(), rs -> rs.getString("description")))
                .contains("attempt 2");
        roleRepository.deleteAllForceById(List.of(id));
    }
}
