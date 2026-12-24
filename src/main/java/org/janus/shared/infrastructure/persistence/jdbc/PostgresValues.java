package org.janus.shared.infrastructure.persistence.jdbc;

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

    public static PGobject enumOf(String type, Enum<?> value) {
        return value == null ? null : typed(type, value.name());
    }

    public static List<PGobject> enumsOf(String type, Collection<? extends Enum<?>> values) {
        return values == null ? List.of() : values.stream().map(value -> enumOf(type, value)).toList();
    }

    /**
     * @return the names, for a column of type {@code TEXT[]}
     */
    public static String[] namesOf(Collection<? extends Enum<?>> values) {
        return values.stream().map(Enum::name).toArray(String[]::new);
    }

    /**
     * Reads a column of type {@code TEXT[]}.
     */
    public static Set<String> textsOf(ResultSet rs, String column) throws SQLException {
        return new LinkedHashSet<>(List.of((String[]) rs.getArray(column).getArray()));
    }

    /**
     * Reads what {@link #namesOf} wrote.
     */
    public static <E extends Enum<E>> Set<E> enumsIn(ResultSet rs, String column, Class<E> type) throws SQLException {
        Set<E> values = EnumSet.noneOf(type);
        textsOf(rs, column).forEach(name -> values.add(Enum.valueOf(type, name)));
        return values;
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
