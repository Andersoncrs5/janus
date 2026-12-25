package org.janus.modules.scim.domain.patch;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.filter.Filter;
import org.janus.modules.scim.domain.filter.FilterMatcher;
import org.janus.modules.scim.domain.filter.FilterParser;
import org.janus.modules.scim.domain.filter.Operator;
import org.janus.modules.scim.domain.filter.Target;
import org.janus.modules.scim.domain.resource.ResourceReader;
import org.janus.modules.scim.domain.resource.ScimProblem;
import org.janus.modules.scim.domain.schema.Attribute;
import org.janus.modules.scim.domain.schema.AttributePath;
import org.janus.modules.scim.domain.schema.ResourceSchema;
import org.janus.shared.domain.result.Result;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.util.stream.Collectors.toCollection;
import static java.util.stream.Collectors.toSet;

/**
 * Changes some things of a resource (RFC 7644, section 3.5.2). It also does what the systems out there ask for and the
 * RFC does not know:
 * <ul>
 * <li>names with a path inside of the value, such as {@code {"name.givenName": "Ana"}}
 * <li>to change a value that is not there yet, such as the first {@code emails[type eq "work"].value}
 * <li>to remove only the members that are in the value, which would otherwise be all of them
 * <li>the id of the resource among what changes
 * </ul>
 */
public final class ResourcePatch {

    private static final String PRIMARY = "primary";

    private final Map<String, Object> resource;
    private final ResourceSchema schema;

    private ResourcePatch(Map<String, Object> resource, ResourceSchema schema) {
        this.resource = resource;
        this.schema = schema;
    }

    /**
     * @param before in the words of the schema. It stays as it is
     */
    public static Result<Map<String, Object>> apply(
            Map<String, Object> before, List<PatchOperation> operations, ResourceSchema schema) {
        ResourcePatch patch = new ResourcePatch(copyOf(before), schema);
        for (PatchOperation operation : operations) {
            Result<Void> done = patch.apply(operation);
            if (done.isFailure()) {
                return done.asFailure();
            }
        }
        return Result.ok(patch.resource);
    }

    private static Map<String, Object> copyOf(Map<?, ?> original) {
        Map<String, Object> copy = new LinkedHashMap<>();
        original.forEach((name, value) -> copy.put(name.toString(), switch (value) {
            case Map<?, ?> parts -> copyOf(parts);
            case List<?> values -> values.stream()
                    .map(one -> one instanceof Map<?, ?> parts ? copyOf(parts) : one)
                    .collect(toCollection(ArrayList::new));
            default -> value;
        }));
        return copy;
    }

    private Result<Void> apply(PatchOperation operation) {
        if (operation.path() != null) {
            return apply(operation, false);
        }
        if (operation.action() == PatchAction.REMOVE) {
            return ScimProblem.NO_TARGET.because("Say in 'path' what to remove");
        }
        if (!(operation.value() instanceof Map<?, ?> values)) {
            return ScimProblem.INVALID_VALUE.because("Without a 'path', the 'value' has to say what each thing is");
        }
        for (Map.Entry<?, ?> entry : values.entrySet()) {
            PatchOperation one =
                    new PatchOperation(operation.action(), entry.getKey().toString(), entry.getValue());
            Result<Void> done = apply(one, true);
            if (done.isFailure()) {
                return done;
            }
        }
        return Result.ok();
    }

    /**
     * @param isOneOfMany whether the other system says all that it knows, with things that it cannot change
     */
    private Result<Void> apply(PatchOperation operation, boolean isOneOfMany) {
        return FilterParser.parsePath(operation.path(), schema).flatMap(target -> {
            if (target.path() == null) {
                return Result.ok();
            }
            if (target.path().attribute().isReadOnly()) {
                return isOneOfMany
                        ? Result.ok()
                        : ScimProblem.MUTABILITY.because("Nobody can change '" + target.path().name() + "'");
            }
            if (operation.action() == PatchAction.REMOVE) {
                return remove(target, operation.value());
            }
            if (operation.value() == null) {
                return operation.action() == PatchAction.REPLACE ? remove(target, null) : Result.ok();
            }
            return target.filter() == null
                    ? put(target.path(), operation.value(), operation.action() == PatchAction.REPLACE)
                    : putIntoSome(target, operation.value());
        });
    }

    private Result<Void> put(AttributePath path, Object given, boolean isInsteadOfAll) {
        Attribute attribute = path.attribute();
        if (path.part() != null) {
            List<Map<String, Object>> places = valuesOf(attribute);
            if (places.isEmpty()) {
                places = List.of(addTo(attribute, new LinkedHashMap<>()));
            }
            return putPart(places, path.part(), given);
        }
        return ResourceReader.valueOf(attribute, given).flatMap(value -> {
            if (value == null) {
                return isInsteadOfAll ? remove(new Target(path, null), null) : Result.ok();
            }
            if (attribute.multiValued()) {
                putAll(attribute, value, isInsteadOfAll);
            } else if (attribute.isComplex()) {
                resource.merge(attribute.name(), value, (old, more) -> {
                    partsOf(old).putAll(partsOf(more));
                    return old;
                });
            } else {
                resource.put(attribute.name(), value);
            }
            return Result.ok();
        });
    }

    /**
     * A value that is there already only gets the parts that are new.
     */
    private void putAll(Attribute attribute, Object given, boolean isInsteadOfAll) {
        Map<Object, Map<String, Object>> values = new LinkedHashMap<>();
        if (!isInsteadOfAll) {
            valuesOf(attribute).forEach(value -> values.put(keyOf(value), value));
        }
        List<Map<String, Object>> more = mapsIn(given);
        more.forEach(value -> values.merge(keyOf(value), value, (old, parts) -> {
            old.putAll(parts);
            return old;
        }));
        List<Map<String, Object>> all = new ArrayList<>(values.values());
        more.stream().filter(ResourcePatch::isPrimary).findFirst()
                .ifPresent(first -> keepPrimary(all, List.of(values.get(keyOf(first)))));
        resource.put(attribute.name(), all);
    }

    /**
     * @return what tells a value apart from the others: the value itself, or all of its parts without one
     */
    private static Object keyOf(Map<String, Object> value) {
        return value.getOrDefault(Attribute.VALUE, value);
    }

    private Result<Void> putIntoSome(Target target, Object given) {
        Attribute attribute = target.path().attribute();
        List<Map<String, Object>> found = valuesOf(attribute).stream()
                .filter(value -> FilterMatcher.matches(target.filter(), value))
                .toList();
        if (found.isEmpty()) {
            Map<String, Object> wanted = new LinkedHashMap<>();
            if (!isDescribed(target.filter(), wanted)) {
                return ScimProblem.NO_TARGET.because("Nothing in '" + attribute.name() + "' is what the path says");
            }
            found = List.of(addTo(attribute, wanted));
        }
        if (target.path().part() != null) {
            return putPart(found, target.path().part(), given);
        }
        List<Map<String, Object>> places = found;
        return ResourceReader.valueOf(attribute, given).flatMap(value -> {
            mapsIn(value).forEach(parts -> places.forEach(place -> place.putAll(parts)));
            return keepPrimary(valuesOf(attribute), places);
        });
    }

    private Result<Void> putPart(List<Map<String, Object>> places, Attribute part, Object given) {
        return ResourceReader.partOf(part, given).flatMap(value -> {
            places.forEach(place -> place.put(part.name(), value));
            return Result.ok();
        });
    }

    /**
     * Only one of the values is the primary one, and it is the last one that somebody said it about.
     */
    private static Result<Void> keepPrimary(List<Map<String, Object>> all, List<Map<String, Object>> changed) {
        if (changed.stream().anyMatch(ResourcePatch::isPrimary)) {
            // Two values may have the same words in them, and are not the same for that
            Set<Map<String, Object>> same = Collections.newSetFromMap(new IdentityHashMap<>());
            same.addAll(changed);
            all.stream().filter(value -> !same.contains(value))
                    .forEach(value -> value.computeIfPresent(PRIMARY, (_, _) -> false));
        }
        return Result.ok();
    }

    private static boolean isPrimary(Map<String, Object> value) {
        return Boolean.TRUE.equals(value.get(PRIMARY));
    }

    /**
     * @param value gets what the filter says, as in {@code type eq "work"}
     * @return whether the filter says what the value has, and not only what it looks for
     */
    private static boolean isDescribed(Filter filter, Map<String, Object> value) {
        return switch (filter) {
            case Filter.And(Filter left, Filter right) -> isDescribed(left, value) && isDescribed(right, value);
            case Filter.Comparison(AttributePath path, Operator operator, Object wanted)
                    when operator == Operator.EQUAL -> {
                value.put(path.name(), wanted);
                yield true;
            }
            default -> false;
        };
    }

    /**
     * @param given only these, when the attribute has several values
     */
    private Result<Void> remove(Target target, @Nullable Object given) {
        Attribute attribute = target.path().attribute();
        List<Map<String, Object>> values = valuesOf(attribute);
        if (target.path().part() != null) {
            values.stream().filter(value -> isMeant(target.filter(), value))
                    .forEach(value -> value.remove(target.path().part().name()));
            values.removeIf(Map::isEmpty);
        } else if (target.filter() != null) {
            values.removeIf(value -> isMeant(target.filter(), value));
        } else if (given != null && attribute.multiValued()) {
            return ResourceReader.valueOf(attribute, given).flatMap(some -> {
                Set<Object> gone = mapsIn(some).stream().map(ResourcePatch::keyOf).collect(toSet());
                return replace(attribute, values.stream().filter(value -> !gone.contains(keyOf(value))).toList());
            });
        } else {
            values.clear();
        }
        return replace(attribute, values);
    }

    private static boolean isMeant(@Nullable Filter filter, Map<String, Object> value) {
        return filter == null || FilterMatcher.matches(filter, value);
    }

    private Result<Void> replace(Attribute attribute, List<Map<String, Object>> values) {
        if (values.isEmpty()) {
            resource.remove(attribute.name());
        } else {
            resource.put(attribute.name(), attribute.multiValued() ? new ArrayList<>(values) : values.getFirst());
        }
        return Result.ok();
    }

    /**
     * @return the parts of the values that the attribute has, which is one when it cannot have more. They are those of
     * the resource, so that a change of them is a change of it
     */
    private List<Map<String, Object>> valuesOf(Attribute attribute) {
        Object value = resource.get(attribute.name());
        return value instanceof List<?> || value instanceof Map<?, ?> ? mapsIn(value) : new ArrayList<>();
    }

    private Map<String, Object> addTo(Attribute attribute, Map<String, Object> value) {
        List<Map<String, Object>> values = valuesOf(attribute);
        values.add(value);
        replace(attribute, values);
        return value;
    }

    private static List<Map<String, Object>> mapsIn(Object value) {
        List<Map<String, Object>> maps = new ArrayList<>();
        (value instanceof List<?> several ? several : List.of(value)).forEach(one -> maps.add(partsOf(one)));
        return maps;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> partsOf(Object value) {
        return (Map<String, Object>) value;
    }
}
