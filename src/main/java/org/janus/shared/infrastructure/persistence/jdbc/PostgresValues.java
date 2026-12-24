package org.janus.shared.infrastructure.persistence.jdbc;

import org.postgresql.util.PGobject;

import java.sql.SQLException;
import java.util.Collection;
import java.util.List;

/**
 * Converts values to PostgreSQL types that JDBC cannot infer.
 */
public final class PostgresValues {

    private PostgresValues() {
    }

    public static PGobject jsonb(String json) {
        return json == null ? null : typed("jsonb", json);
    }

    public static PGobject enumOf(String type, Enum<?> value) {
        return value == null ? null : typed(type, value.name());
    }

    public static List<PGobject> enumsOf(String type, Collection<? extends Enum<?>> values) {
        return values == null ? List.of() : values.stream().map(value -> enumOf(type, value)).toList();
    }

    private static PGobject typed(String type, String value) {
        try {
            PGobject object = new PGobject();
            object.setType(type);
            object.setValue(value);
            return object;
        } catch (SQLException e) {
            throw new IllegalArgumentException("Invalid value for PostgreSQL type " + type, e);
        }
    }
}
