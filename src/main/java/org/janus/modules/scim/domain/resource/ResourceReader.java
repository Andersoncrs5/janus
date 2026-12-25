package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.filter.Values;
import org.janus.modules.scim.domain.schema.Attribute;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.janus.shared.domain.result.Result;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Puts what another system says in the words of the schema: the names have the capital letters that they should, the
 * values are of the right type, and what Janus does not know or decides alone is not there.
 */
public final class ResourceReader {

    private ResourceReader() {
    }

    public static Result<Map<String, Object>> read(Map<String, Object> given, ResourceSchema schema) {
        return read(given, name -> schema.attribute(name));
    }

    private static Result<Map<String, Object>> read(
            Map<?, ?> given, Function<String, Optional<Attribute>> attributes) {
        Map<String, Object> resource = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : given.entrySet()) {
            Attribute attribute = attributes.apply(entry.getKey().toString()).orElse(null);
            if (attribute != null && !attribute.isReadOnly()) {
                Result<Object> value = valueOf(attribute, entry.getValue());
                if (value.isFailure()) {
                    return value.asFailure();
                }
                if (value.getData() != null) {
                    resource.put(attribute.name(), value.getData());
                }
            }
        }
        return Result.ok(resource);
    }

    /**
     * @return the value as the attribute has it, or {@code null} when there is none
     */
    public static Result<Object> valueOf(Attribute attribute, @Nullable Object given) {
        if (given == null) {
            return Result.ok(null);
        }
        return attribute.multiValued()
                ? valuesOf(attribute, given instanceof List<?> several ? several : List.of(given))
                : oneOf(attribute, given);
    }

    private static Result<Object> valuesOf(Attribute attribute, List<?> given) {
        List<Object> values = new ArrayList<>();
        for (Object one : given) {
            Result<Object> value = one == null ? Result.ok(null) : oneOf(attribute, one);
            if (value.isFailure()) {
                return value;
            }
            if (value.getData() != null) {
                values.add(value.getData());
            }
        }
        return Result.ok(values.isEmpty() ? null : values);
    }

    private static Result<Object> oneOf(Attribute attribute, Object given) {
        if (!attribute.isComplex()) {
            return partOf(attribute, given);
        }
        return given instanceof Map<?, ?> parts
                ? read(parts, attribute::part).map(value -> value.isEmpty() ? null : value)
                : ScimProblem.INVALID_VALUE.because("'" + attribute.name() + "' has parts, and this has none");
    }

    /**
     * @return a value that has no parts
     */
    public static Result<Object> partOf(Attribute attribute, Object given) {
        return Values.read(attribute.type(), given).map(Result::ok).orElseGet(() ->
                ScimProblem.INVALID_VALUE.because("'%s' is of the type %s, and this is not"
                        .formatted(attribute.name(), attribute.type().getValue())));
    }
}
