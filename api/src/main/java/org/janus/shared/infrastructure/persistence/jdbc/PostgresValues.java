package org.janus.shared.infrastructure.persistence.jdbc;

import org.janus.shared.domain.enums.EnumValue;
import org.postgresql.util.PGobject;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Converts values to PostgreSQL types that JDBC cannot infer.
 */
public final class PostgresValues {

    private PostgresValues() {
    }

    public static PGobject jsonb(String json) {
        return json == null ? null : typed("jsonb", json);
    }

    /**
     * @return a value that keeps the text as it is, unlike {@link #jsonb}
     */
    public static PGobject json(String json) {
        return json == null ? null : typed("json", json);
    }

    /**
     * @return the values, for a column of type {@code TEXT[]}
     */
    public static String[] valuesOf(Collection<? extends EnumValue> constants) {
        return constants.stream().map(EnumValue::getValue).toArray(String[]::new);
    }

    /**
     * Reads a column of type {@code TEXT[]}.
     */
    public static Set<String> textsOf(ResultSet rs, String column) throws SQLException {
        return new LinkedHashSet<>(List.of((String[]) rs.getArray(column).getArray()));
    }

    /**
     * Reads what {@link #valuesOf} wrote.
     */
    public static <E extends Enum<E> & EnumValue> Set<E> enumsIn(ResultSet rs, String column, Class<E> type)
            throws SQLException {
        Set<E> constants = EnumSet.noneOf(type);
        textsOf(rs, column).forEach(value -> constants.add(EnumValue.of(type, value)));
        return constants;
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
