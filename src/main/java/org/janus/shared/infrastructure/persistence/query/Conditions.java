package org.janus.shared.infrastructure.persistence.query;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * WHERE clause shared by {@link Select}, {@link Update} and {@link Delete}.
 * <p>
 * {@code where*} conditions are mandatory: a null value is a programming error, because dropping the condition would
 * make the statement match every row. {@code filter*} conditions are optional and skipped when there is no value.
 */
@SuppressWarnings("unchecked")
public abstract class Conditions<Q extends Conditions<Q>> {

    private final List<String> conditions = new ArrayList<>();
    private final List<Object> arguments = new ArrayList<>();

    public Q where(String column, Object value) {
        return add(column + " = ?", required(column, value));
    }

    public Q whereIgnoreCase(String column, String value) {
        return add("LOWER(" + column + ") = LOWER(?)", required(column, value));
    }

    public Q whereIn(String column, Collection<?> values) {
        required(column, values);
        if (values.isEmpty()) {
            return add("FALSE");
        }
        String placeholders = String.join(", ", Collections.nCopies(values.size(), "?"));
        return add(column + " IN (" + placeholders + ")", values.toArray());
    }

    public Q notDeleted() {
        return add("deleted_at IS NULL");
    }

    public Q and(String condition, Object... values) {
        return add("(" + condition + ")", values);
    }

    public Q filterEqual(String column, Object value) {
        return value == null ? (Q) this : where(column, value);
    }

    public Q filterContains(String column, String text) {
        if (text == null || text.isBlank()) {
            return (Q) this;
        }
        return add(column + " ILIKE ? ESCAPE '\\'", "%" + escape(text.strip()) + "%");
    }

    public Q filterStartsWith(String column, String text) {
        return text == null ? (Q) this : add(column + " LIKE ? ESCAPE '\\'", escape(text) + "%");
    }

    public Q filterFrom(String column, Object min) {
        return min == null ? (Q) this : add(column + " >= ?", min);
    }

    public Q filterTo(String column, Object max) {
        return max == null ? (Q) this : add(column + " <= ?", max);
    }

    public Q filterIn(String column, Collection<?> values) {
        return values == null || values.isEmpty() ? (Q) this : whereIn(column, values);
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    protected boolean hasConditions() {
        return !conditions.isEmpty();
    }

    protected String whereClause() {
        return conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
    }

    protected List<Object> arguments() {
        return arguments;
    }

    private Q add(String condition, Object... values) {
        conditions.add(condition);
        arguments.addAll(Arrays.asList(values));
        return (Q) this;
    }

    private static <T> T required(String column, T value) {
        if (value == null) {
            throw new IllegalArgumentException("Condition on column '" + column + "' needs a value");
        }
        return value;
    }
}
