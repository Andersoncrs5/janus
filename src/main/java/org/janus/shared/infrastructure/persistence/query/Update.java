package org.janus.shared.infrastructure.persistence.query;

import java.util.ArrayList;
import java.util.List;

public final class Update extends Conditions<Update> implements Columns {

    private final String table;
    private final List<String> assignments = new ArrayList<>();
    private final List<Object> values = new ArrayList<>();
    private List<String> returning = List.of();

    public Update(String table) {
        this.table = table;
    }

    @Override
    public Update set(String column, Object value) {
        assignments.add(column + " = ?");
        values.add(value);
        return this;
    }

    @Override
    public Update setOnInsert(String column, Object value) {
        return this;
    }

    public Update setExpression(String assignment) {
        assignments.add(assignment);
        return this;
    }

    public Update returning(String... columns) {
        this.returning = List.of(columns);
        return this;
    }

    public SqlStatement toSql() {
        if (!hasConditions()) {
            throw new IllegalStateException("Refusing to update every row of " + table);
        }
        List<Object> parameters = new ArrayList<>(values);
        parameters.addAll(arguments());
        String sql = "UPDATE " + table + " SET " + String.join(", ", assignments) + whereClause()
                + (returning.isEmpty() ? "" : " RETURNING " + String.join(", ", returning));
        return new SqlStatement(sql, parameters);
    }
}
