package org.janus.modules.scim.adapter.out.persistence;

import org.janus.modules.scim.adapter.out.persistence.ResourceColumns.Children;
import org.janus.modules.scim.domain.filter.Filter;
import org.janus.modules.scim.domain.filter.Operator;
import org.janus.modules.scim.domain.resource.Ids;
import org.janus.modules.scim.domain.schema.Attribute;
import org.janus.modules.scim.domain.schema.AttributePath;
import org.janus.modules.scim.domain.schema.AttributeType;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static java.util.stream.Collectors.joining;

/**
 * Turns a filter into a condition. The names come from {@link ResourceColumns} and the values go as parameters, so
 * nothing that a client writes becomes SQL.
 */
final class FilterSql {

    private static final Set<String> IDS = Set.of("id", "g.id", "m.user_id");
    private static final String NOTHING = "FALSE";

    private final ResourceColumns resource;
    private final List<Object> values = new ArrayList<>();

    private FilterSql(ResourceColumns resource) {
        this.resource = resource;
    }

    /**
     * @return nothing when Janus cannot look for one of the attributes
     */
    static Optional<SqlStatement> conditionOf(Filter filter, ResourceColumns resource) {
        FilterSql sql = new FilterSql(resource);
        try {
            String condition = sql.condition(filter, name -> resource.columns().get(name));
            return Optional.of(new SqlStatement(condition, sql.values));
        } catch (NoSuchElementException e) {
            return Optional.empty();
        }
    }

    private String condition(Filter filter, UnaryOperator<String> columns) {
        return switch (filter) {
            case Filter.And(Filter left, Filter right) ->
                    "(" + condition(left, columns) + " AND " + condition(right, columns) + ")";
            case Filter.Or(Filter left, Filter right) ->
                    "(" + condition(left, columns) + " OR " + condition(right, columns) + ")";
            case Filter.Not(Filter inner) -> "NOT " + condition(inner, columns);
            case Filter.Present(AttributePath path) -> present(path, columns);
            case Filter.Comparison comparison -> comparison(comparison, columns);
            case Filter.Any(Attribute attribute, Filter inner) -> any(attribute, inner);
        };
    }

    private String present(AttributePath path, UnaryOperator<String> columns) {
        Children children = resource.children().get(path.attribute().name());
        if (children != null) {
            return exists(children, columnOf(path.toValue().orElse(path), name -> partIn(children, name))
                    + " IS NOT NULL");
        }
        if (path.target().isComplex()) {
            return path.attribute().parts().stream()
                    .map(part -> columns.apply(new AttributePath(path.attribute(), part).name()))
                    .filter(Objects::nonNull)
                    .map(column -> column + " IS NOT NULL")
                    .collect(joining(" OR ", "(", ")"));
        }
        return "(" + columnOf(path, columns) + " IS NOT NULL)";
    }

    private String comparison(Filter.Comparison comparison, UnaryOperator<String> columns) {
        AttributePath path = comparison.path();
        Children children = resource.children().get(path.attribute().name());
        if (children != null) {
            return exists(children, compare(columnOf(path, name -> partIn(children, name)), comparison));
        }
        String lookup = comparison.operator() == Operator.EQUAL ? resource.lookups().get(path.name()) : null;
        return lookup == null ? compare(columnOf(path, columns), comparison) : lookUp(lookup, comparison.value());
    }

    private String lookUp(String lookup, Object value) {
        lookup.chars().filter(letter -> letter == '?').forEach(mark -> values.add(value));
        return "(" + lookup + ")";
    }

    /**
     * What a resource has only one of is in its own row, whatever the protocol says about it.
     */
    private String any(Attribute attribute, Filter inner) {
        Children children = resource.children().get(attribute.name());
        return children == null
                ? condition(inner, part -> resource.columns().get(attribute.name() + "." + part))
                : exists(children, condition(inner, children.columns()::get));
    }

    private static String partIn(Children children, String path) {
        return children.columns().get(path.substring(path.indexOf('.') + 1));
    }

    private static String exists(Children children, String condition) {
        return "EXISTS (SELECT 1 FROM " + children.source() + " AND " + condition + ")";
    }

    private static String columnOf(AttributePath path, UnaryOperator<String> columns) {
        return Optional.ofNullable(columns.apply(path.name())).orElseThrow();
    }

    /**
     * What is not there is different from everything, and is never {@code NULL}: that would be neither true nor false,
     * and a {@code NOT} before it would not make it true.
     */
    private String compare(String column, Filter.Comparison comparison) {
        Operator operator = comparison.operator();
        if (IDS.contains(column)) {
            return compareId(column, operator, (String) comparison.value());
        }
        boolean isFolded = comparison.value() instanceof String && !comparison.path().target().caseExact();
        String left = isFolded ? "LOWER(" + column + ")" : column;
        String right = isFolded ? "LOWER(?)" : "?";
        values.add(comparison.value());
        return switch (operator) {
            case EQUAL -> there(column, left + " = " + right);
            case NOT_EQUAL -> "(" + left + " IS DISTINCT FROM " + right + ")";
            case CONTAINS -> there(column, "STRPOS(" + left + ", " + right + ") > 0");
            case STARTS_WITH -> there(column, "STARTS_WITH(" + left + ", " + right + ")");
            case ENDS_WITH -> there(column, "STARTS_WITH(REVERSE(" + left + "), REVERSE(" + right + "))");
            case GREATER -> there(column, left + " > " + right);
            case GREATER_OR_EQUAL -> there(column, left + " >= " + right);
            case LESS -> there(column, left + " < " + right);
            case LESS_OR_EQUAL -> there(column, left + " <= " + right);
        };
    }

    private static String there(String column, String condition) {
        return "(" + column + " IS NOT NULL AND " + condition + ")";
    }

    /**
     * Only an id finds an id, and an index helps with it. Nobody looks for a part of one.
     */
    private String compareId(String column, Operator operator, String text) {
        if (operator != Operator.EQUAL && operator != Operator.NOT_EQUAL) {
            throw new NoSuchElementException("Ids are only the same or not");
        }
        UUID id = Ids.read(text).orElse(null);
        if (id == null) {
            return operator == Operator.EQUAL ? NOTHING : "NOT " + NOTHING;
        }
        values.add(id);
        return "(" + column + (operator == Operator.EQUAL ? " = ?)" : " <> ?)");
    }

    /**
     * @return what to sort by, or nothing when that is not one thing
     */
    static Optional<String> orderOf(AttributePath path, ResourceColumns resource) {
        return Optional.ofNullable(resource.columns().get(path.name()))
                .map(column -> path.target().type() == AttributeType.STRING && !path.target().caseExact()
                        ? "LOWER(" + column + ")"
                        : column);
    }
}
