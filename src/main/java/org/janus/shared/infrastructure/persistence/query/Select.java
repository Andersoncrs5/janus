package org.janus.shared.infrastructure.persistence.query;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class Select extends Conditions<Select> {

    private final String table;
    private final List<String> joins = new ArrayList<>();
    private final List<String> ordering = new ArrayList<>();
    private String columns = "*";
    private Integer limit;
    private Long offset;
    private boolean forUpdate;

    public Select(String table) {
        this.table = table;
    }

    public Select columns(String columns) {
        this.columns = columns;
        return this;
    }

    public Select join(String tableAndCondition) {
        joins.add(" JOIN " + tableAndCondition);
        return this;
    }

    public Select orderBy(String... terms) {
        ordering.addAll(Arrays.asList(terms));
        return this;
    }

    public Select limit(int limit) {
        this.limit = limit;
        return this;
    }

    public Select offset(long offset) {
        this.offset = offset;
        return this;
    }

    public Select forUpdate() {
        this.forUpdate = true;
        return this;
    }

    public SqlStatement toSql() {
        StringBuilder sql = new StringBuilder("SELECT ").append(columns).append(source());
        if (!ordering.isEmpty()) {
            sql.append(" ORDER BY ").append(String.join(", ", ordering));
        }
        if (limit != null) {
            sql.append(" LIMIT ").append(limit);
        }
        if (offset != null) {
            sql.append(" OFFSET ").append(offset);
        }
        if (forUpdate) {
            sql.append(" FOR UPDATE");
        }
        return new SqlStatement(sql.toString(), arguments());
    }

    public SqlStatement toCount() {
        return new SqlStatement("SELECT COUNT(*)" + source(), arguments());
    }

    public SqlStatement toExists() {
        return new SqlStatement("SELECT EXISTS (SELECT 1" + source() + ")", arguments());
    }

    private String source() {
        return " FROM " + table + String.join("", joins) + whereClause();
    }
}
