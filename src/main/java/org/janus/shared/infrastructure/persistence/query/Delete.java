package org.janus.shared.infrastructure.persistence.query;

public final class Delete extends Conditions<Delete> {

    private final String table;

    public Delete(String table) {
        this.table = table;
    }

    public SqlStatement toSql() {
        if (!hasConditions()) {
            throw new IllegalStateException("Refusing to delete every row of " + table);
        }
        return new SqlStatement("DELETE FROM " + table + whereClause(), arguments());
    }
}
