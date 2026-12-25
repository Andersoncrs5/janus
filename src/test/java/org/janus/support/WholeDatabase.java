package org.janus.support;

import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.List;

/**
 * Looks for something in every table, also in the ones that do not exist yet.
 */
public record WholeDatabase(JdbcExecutor jdbc) {

    public List<String> tables() {
        return jdbc.list(new SqlStatement("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public' AND table_type = 'BASE TABLE'""", List.of()), rs -> rs.getString(1));
    }

    /**
     * @return the tables where the text is, in any column
     */
    public List<String> tablesWith(String text) {
        return tables().stream()
                .filter(table -> jdbc.exists(new SqlStatement(
                        "SELECT EXISTS (SELECT 1 FROM %1$s WHERE to_jsonb(%1$s)::text ILIKE ?)".formatted(table),
                        List.of("%" + text + "%"))))
                .toList();
    }
}
