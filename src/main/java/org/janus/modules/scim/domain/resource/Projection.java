package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.schema.AttributePath;
import org.janus.modules.scim.domain.schema.ResourceSchema;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static java.util.stream.Collectors.toUnmodifiableSet;

/**
 * What of a resource somebody wants to see (RFC 7644, section 3.9).
 *
 * @param wanted   in small letters. Everything, when it is empty
 * @param unwanted in small letters
 */
public record Projection(Set<String> wanted, Set<String> unwanted) {

    private static final Set<String> ALWAYS = Set.of("id", "schemas");

    /**
     * @param attributes separated by commas, maybe with the id of the schema before each name
     */
    public static Projection of(@Nullable String attributes, @Nullable String excluded, ResourceSchema schema) {
        return new Projection(namesIn(attributes, schema), namesIn(excluded, schema));
    }

    private static Set<String> namesIn(@Nullable String text, ResourceSchema schema) {
        return text == null
                ? Set.of()
                : Arrays.stream(text.split(","))
                        .map(String::strip)
                        .filter(name -> !name.isEmpty())
                        .map(name -> schema.path(name).map(AttributePath::name).orElse(name))
                        .map(name -> name.toLowerCase(Locale.ROOT))
                        .collect(toUnmodifiableSet());
    }

    public boolean includes(String attribute) {
        String name = attribute.toLowerCase(Locale.ROOT);
        return ALWAYS.contains(name) || !unwanted.contains(name)
                && (wanted.isEmpty() || wanted.contains(name)
                || wanted.stream().anyMatch(path -> path.startsWith(name + ".")));
    }

    public Map<String, Object> of(Map<String, Object> resource) {
        Map<String, Object> seen = new LinkedHashMap<>();
        resource.forEach((name, value) -> {
            if (includes(name)) {
                seen.put(name, value);
                if (value instanceof List<?> several) {
                    seen.put(name, several.stream().map(one -> partsOf(name, one)).toList());
                } else {
                    seen.put(name, partsOf(name, value));
                }
            }
        });
        return seen;
    }

    private Object partsOf(String attribute, Object value) {
        if (!(value instanceof Map<?, ?> parts) || wanted.contains(attribute.toLowerCase(Locale.ROOT))) {
            return value;
        }
        Map<String, Object> seen = new LinkedHashMap<>();
        parts.forEach((name, part) -> {
            if (wanted.isEmpty() && !unwanted.contains(pathOf(attribute, name))
                    || wanted.contains(pathOf(attribute, name))) {
                seen.put(name.toString(), part);
            }
        });
        return seen;
    }

    private static String pathOf(String attribute, Object part) {
        return (attribute + "." + part).toLowerCase(Locale.ROOT);
    }
}
