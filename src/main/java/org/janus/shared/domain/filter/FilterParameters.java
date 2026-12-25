package org.janus.shared.domain.filter;

import jakarta.ws.rs.QueryParam;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The parameters of the query that a filter has. Some of them belong to another one, whose name they begin with:
 * {@code version_min} and {@code version_max} say between what {@code version} is, and {@code name_match} says where
 * the text of {@code name} is.
 */
public final class FilterParameters {

    public static final String MIN = "_min";
    public static final String MAX = "_max";
    public static final String MATCH = "_match";

    private static final ClassValue<FilterParameters> KNOWN = new ClassValue<>() {
        @Override
        protected FilterParameters computeValue(Class<?> type) {
            return new FilterParameters(type);
        }
    };

    private final Map<String, Field> fields = new LinkedHashMap<>();
    private final Map<String, String> names = new LinkedHashMap<>();

    private FilterParameters(Class<?> type) {
        for (Class<?> owner = type; owner != null; owner = owner.getSuperclass()) {
            for (Field field : owner.getDeclaredFields()) {
                QueryParam parameter = field.getAnnotation(QueryParam.class);
                if (parameter != null && field.trySetAccessible()) {
                    fields.putIfAbsent(parameter.value(), field);
                    names.putIfAbsent(field.getName(), parameter.value());
                }
            }
        }
    }

    public static FilterParameters of(Class<?> type) {
        return KNOWN.get(type);
    }

    public Set<String> names() {
        return Collections.unmodifiableSet(fields.keySet());
    }

    public Optional<String> nameOf(String field) {
        return Optional.ofNullable(names.get(field));
    }

    @Nullable
    Object read(Object filter, String name) {
        Field field = fields.get(name);
        try {
            return field == null ? null : field.get(filter);
        } catch (IllegalAccessException problem) {
            throw new IllegalStateException(problem);
        }
    }
}
