package org.janus.shared.infrastructure.persistence.jdbc;

import org.janus.shared.domain.exception.DataAccessException;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.sql.BatchUpdateException;
import java.sql.SQLException;

final class SqlExceptionTranslator {

    private SqlExceptionTranslator() {
    }

    static RuntimeException translate(SQLException e, SqlStatement statement) {
        if (e instanceof BatchUpdateException && e.getNextException() != null) {
            return translate(e.getNextException(), statement);
        }
        Kind kind = kindOf(e.getSQLState());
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

    private static Kind kindOf(String sqlState) {
        if (sqlState == null) {
            return null;
        }
        return switch (sqlState) {
            case "23505", "23P01" -> Kind.UNIQUE;
            case "23503", "23001" -> Kind.FOREIGN_KEY;
            case "23502" -> Kind.NOT_NULL;
            case "23514" -> Kind.CHECK;
            default -> sqlState.startsWith("22") ? Kind.INVALID : sqlState.startsWith("23") ? Kind.OTHER : null;
        };
    }
}
