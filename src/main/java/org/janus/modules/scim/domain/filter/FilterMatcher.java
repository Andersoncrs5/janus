package org.janus.modules.scim.domain.filter;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.schema.AttributePath;

import java.util.Locale;
import java.util.Map;

/**
 * Says whether one of the values of an attribute is what a filter looks for. The database does it for whole resources.
 */
public final class FilterMatcher {

    private FilterMatcher() {
    }

    public static boolean matches(Filter filter, Map<String, Object> value) {
        return switch (filter) {
            case Filter.And(Filter left, Filter right) -> matches(left, value) && matches(right, value);
            case Filter.Or(Filter left, Filter right) -> matches(left, value) || matches(right, value);
            case Filter.Not(Filter inner) -> !matches(inner, value);
            case Filter.Present(AttributePath path) -> value.containsKey(path.name());
            case Filter.Comparison comparison -> matches(comparison, value.get(comparison.path().name()));
            case Filter.Any _ -> false;
        };
    }

    private static boolean matches(Filter.Comparison comparison, @Nullable Object found) {
        Object wanted = comparison.value();
        if (found == null || !found.getClass().equals(wanted.getClass())) {
            return comparison.operator() == Operator.NOT_EQUAL;
        }
        return found instanceof String text && !comparison.path().target().caseExact()
                ? matches(comparison.operator(), lower(text), lower((String) wanted))
                : matches(comparison.operator(), found, wanted);
    }

    private static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    @SuppressWarnings("unchecked")
    private static boolean matches(Operator operator, Object found, Object wanted) {
        return switch (operator) {
            case EQUAL -> found.equals(wanted);
            case NOT_EQUAL -> !found.equals(wanted);
            case CONTAINS -> found.toString().contains(wanted.toString());
            case STARTS_WITH -> found.toString().startsWith(wanted.toString());
            case ENDS_WITH -> found.toString().endsWith(wanted.toString());
            case GREATER -> ((Comparable<Object>) found).compareTo(wanted) > 0;
            case GREATER_OR_EQUAL -> ((Comparable<Object>) found).compareTo(wanted) >= 0;
            case LESS -> ((Comparable<Object>) found).compareTo(wanted) < 0;
            case LESS_OR_EQUAL -> ((Comparable<Object>) found).compareTo(wanted) <= 0;
        };
    }
}
