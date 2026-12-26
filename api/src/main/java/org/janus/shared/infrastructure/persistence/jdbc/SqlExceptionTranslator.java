package org.janus.shared.infrastructure.persistence.jdbc;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.exception.DataAccessException;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.exception.ImpossibleTextException;
import org.janus.shared.domain.exception.LostConnectionException;
import org.janus.shared.domain.exception.LostTransactionException;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.sql.BatchUpdateException;
import java.sql.SQLException;
import java.util.Set;

final class SqlExceptionTranslator {

    /**
     * A serialization failure, and a deadlock.
     */
    private static final Set<String> LOST = Set.of("40001", "40P01");

    /**
     * No connection, and a server that stops, that broke or that only starts.
     */
    private static final Set<String> DISCONNECTED = Set.of("08", "57P01", "57P02", "57P03");

    /**
     * No resources, a statement that took too long, and a lock that somebody else holds for too long.
     */
    private static final Set<String> TEMPORARY = Set.of("53", "57", "55P03");

    /**
     * A character that is not one in the database, such as the one with the number zero.
     */
    private static final String IMPOSSIBLE_TEXT = "22021";

    private SqlExceptionTranslator() {
    }

    static RuntimeException translate(SQLException e, SqlStatement statement) {
        if (e instanceof BatchUpdateException && e.getNextException() != null) {
            return translate(e.getNextException(), statement);
        }
        String state = e.getSQLState();
        if (LOST.contains(String.valueOf(state))) {
            return new LostTransactionException("The database gave up the transaction", e);
        }
        if (state != null && DISCONNECTED.stream().anyMatch(state::startsWith)) {
            return new LostConnectionException("The connection to the database is lost", e);
        }
        if (isTemporary(state)) {
            return new UnavailableException("The database does not answer", e);
        }
        if (IMPOSSIBLE_TEXT.equals(state)) {
            return new ImpossibleTextException(e);
        }
        Kind kind = kindOf(state);
        if (kind == null) {
            return new DataAccessException("Error executing: " + statement.sql(), e);
        }
        ServerErrorMessage server = e instanceof PSQLException postgres ? postgres.getServerErrorMessage() : null;
        if (server == null) {
            return new DataIntegrityViolationException(kind, null, null, kind + " violation", e);
        }
        // The detail of the server message repeats the values of the row, so only the summary is kept.
        return new DataIntegrityViolationException(
                kind, server.getConstraint(), server.getColumn(), server.getMessage(), e);
    }

    /**
     * @param sqlState {@code null} when the problem is not from the server: the pool had no connection in time
     */
    private static boolean isTemporary(@Nullable String sqlState) {
        return sqlState == null || TEMPORARY.stream().anyMatch(sqlState::startsWith);
    }

    private static @Nullable Kind kindOf(String sqlState) {
        return switch (sqlState) {
            case "23505", "23P01" -> Kind.UNIQUE;
            case "23503", "23001" -> Kind.FOREIGN_KEY;
            case "23502" -> Kind.NOT_NULL;
            case "23514" -> Kind.CHECK;
            default -> sqlState.startsWith("22") ? Kind.INVALID : sqlState.startsWith("23") ? Kind.OTHER : null;
        };
    }
}
