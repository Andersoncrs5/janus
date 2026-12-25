package org.janus.shared.infrastructure.persistence.jdbc;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Status;
import jakarta.transaction.TransactionSynchronizationRegistry;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;
import org.janus.shared.domain.filter.PageFilterDTO;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.page.SortColumn;
import org.janus.shared.domain.page.SortOrder;
import org.janus.shared.infrastructure.persistence.query.Select;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.sql.DataSource;

/**
 * The only place that opens JDBC connections. A connection opened inside a transaction joins it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class JdbcExecutor {

    private final DataSource dataSource;
    private final TransactionSynchronizationRegistry transactions;
    private final DatabaseRetries retries;

    public <T> List<T> list(SqlStatement statement, RowMapper<T> mapper) {
        return ask(statement, prepared -> {
            try (ResultSet rs = prepared.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
                return rows;
            }
        });
    }

    public <T> Optional<T> first(SqlStatement statement, RowMapper<T> mapper) {
        return ask(statement, prepared -> {
            try (ResultSet rs = prepared.executeQuery()) {
                return rs.next() ? Optional.ofNullable(mapper.map(rs)) : Optional.empty();
            }
        });
    }

    /**
     * @param byDefault what the list is sorted by when nobody says it
     */
    public <T> Page<T> page(Select select, PageFilterDTO filter, SortColumn byDefault, RowMapper<T> mapper) {
        long total = count(select.toCount());
        // What has the same value in all of these columns still has one order, so that no page repeats or misses a row
        Stream<String> orders = SortOrder.parse(filter.getOrders(), byDefault).stream().map(SortOrder::toSql);
        List<T> rows = list(select
                .orderBy(Stream.concat(orders, Stream.of("id")).toArray(String[]::new))
                .limit(filter.getSize())
                .offset(filter.getOffset())
                .toSql(), mapper);
        return Page.of(rows, total, filter.getPage(), filter.getSize());
    }

    public long count(SqlStatement statement) {
        return first(statement, rs -> rs.getLong(1)).orElse(0L);
    }

    public boolean exists(SqlStatement statement) {
        return first(statement, rs -> rs.getBoolean(1)).orElse(false);
    }

    /**
     * @return number of affected rows
     */
    public int execute(SqlStatement statement) {
        return run(statement, PreparedStatement::executeUpdate);
    }

    /**
     * Sends writes that only differ in their values together, which is much faster than one by one.
     *
     * @return number of affected rows
     */
    public int executeAll(List<SqlStatement> statements) {
        if (statements.isEmpty()) {
            return 0;
        }
        SqlStatement first = statements.getFirst();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement prepared = connection.prepareStatement(first.sql())) {
            for (SqlStatement statement : statements) {
                if (!statement.sql().equals(first.sql())) {
                    throw new IllegalArgumentException("Only one kind of statement can run many times");
                }
                bind(prepared, statement);
                prepared.addBatch();
            }
            return IntStream.of(prepared.executeBatch()).sum();
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e, first);
        }
    }

    /**
     * What only reads goes again when the connection breaks. A transaction does it for all of its statements.
     */
    private <T> T ask(SqlStatement statement, Work<T> work) {
        boolean goesAgain = statement.sql().startsWith("SELECT")
                && transactions.getTransactionStatus() == Status.STATUS_NO_TRANSACTION;
        return goesAgain ? retries.run(() -> run(statement, work), () -> "A read") : run(statement, work);
    }

    private <T> T run(SqlStatement statement, Work<T> work) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement prepared = connection.prepareStatement(statement.sql())) {
            bind(prepared, statement);
            return work.on(prepared);
        } catch (SQLException e) {
            throw SqlExceptionTranslator.translate(e, statement);
        }
    }

    private static void bind(PreparedStatement prepared, SqlStatement statement) throws SQLException {
        int index = 1;
        for (Object parameter : statement.parameters()) {
            if (parameter instanceof EnumValue constant) {
                // PostgreSQL finds out the type, which may be a text or an enum of its own
                prepared.setObject(index++, constant.getValue(), Types.OTHER);
            } else {
                prepared.setObject(index++, parameter);
            }
        }
    }

    private interface Work<T> {
        T on(PreparedStatement statement) throws SQLException;
    }
}
