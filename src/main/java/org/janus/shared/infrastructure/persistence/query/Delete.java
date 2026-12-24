package org.janus.shared.infrastructure.persistence.query;

import java.util.List;

public final class Delete extends Conditions<Delete> {

    private final String table;
    private List<String> returning = List.of();

    public Delete(String table) {
        this.table = table;
    }

    public Delete returning(String... columns) {
        this.returning = List.of(columns);
        return this;
    }

    public SqlStatement toSql() {
        if (!hasConditions()) {
            throw new IllegalStateException("Refusing to delete every row of " + table);
        }
        String sql = "DELETE FROM " + table + whereClause()
                + (returning.isEmpty() ? "" : " RETURNING " + String.join(", ", returning));
        return new SqlStatement(sql, arguments());
    }
}
