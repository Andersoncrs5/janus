package org.janus.shared.infrastructure.persistence.query;

import org.janus.shared.domain.filter.TextMatch;
import org.jspecify.annotations.Nullable;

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

    /**
     * For what people write, such as names: capital letters do not matter.
     */
    public Q filterText(String column, @Nullable String text, TextMatch match) {
        if (isBlank(text)) {
            return (Q) this;
        }
        return match == TextMatch.EXACT ? whereIgnoreCase(column, text.strip()) : like(column, "ILIKE", text, match);
    }

    /**
     * For what programs write, such as paths and the names of events. Capital letters matter, and an index can find how
     * such a text starts.
     */
    public Q filterCode(String column, @Nullable String text, TextMatch match) {
        if (isBlank(text)) {
            return (Q) this;
        }
        return match == TextMatch.EXACT ? where(column, text.strip()) : like(column, "LIKE", text, match);
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.isBlank();
    }

    private Q like(String column, String operator, String text, TextMatch match) {
        return add(column + " " + operator + " ? ESCAPE '\\'", match.patternOf(text));
    }

    /**
     * Both ends belong to it, and each of them may be missing.
     */
    public Q filterBetween(String column, @Nullable Object min, @Nullable Object max) {
        if (min != null) {
            add(column + " >= ?", min);
        }
        return max == null ? (Q) this : add(column + " <= ?", max);
    }

    public Q filterIn(String column, Collection<?> values) {
        return values == null || values.isEmpty() ? (Q) this : whereIn(column, values);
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
