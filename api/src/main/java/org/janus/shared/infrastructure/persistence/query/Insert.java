package org.janus.shared.infrastructure.persistence.query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Insert implements Columns {

    private final String table;
    private final Map<String, Object> values = new LinkedHashMap<>();
    private List<String> returning = List.of();
    private boolean ignoreConflict;

    public Insert(String table) {
        this.table = table;
    }

    /**
     * A null value is left out, so the default of the column applies.
     */
    @Override
    public Insert set(String column, Object value) {
        if (value != null) {
            values.put(column, value);
        }
        return this;
    }

    @Override
    public Insert setOnInsert(String column, Object value) {
        return set(column, value);
    }

    public Insert onConflictDoNothing() {
        this.ignoreConflict = true;
        return this;
    }

    public Insert returning(String... columns) {
        this.returning = List.of(columns);
        return this;
    }

    public SqlStatement toSql() {
        String sql = "INSERT INTO " + table
                + " (" + String.join(", ", values.keySet()) + ")"
                + " VALUES (" + String.join(", ", Collections.nCopies(values.size(), "?")) + ")"
                + (ignoreConflict ? " ON CONFLICT DO NOTHING" : "")
                + (returning.isEmpty() ? "" : " RETURNING " + String.join(", ", returning));
        return new SqlStatement(sql, new ArrayList<>(values.values()));
    }
}
