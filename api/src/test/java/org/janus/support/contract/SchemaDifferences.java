package org.janus.support.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a value is not as its schema says. It knows the part of JSON Schema that the description of the API uses.
 */
final class SchemaDifferences {

    private final ApiDocument document;
    private final List<String> differences = new ArrayList<>();

    SchemaDifferences(ApiDocument document) {
        this.document = document;
    }

    List<String> find(JsonNode value, JsonNode schema) {
        compare("$", value, schema);
        return differences;
    }

    private void compare(String place, JsonNode value, JsonNode written) {
        JsonNode schema = resolve(written);
        if (value.isNull() || schema.isEmpty()) {
            return;
        }
        if (schema.has("enum") && !contains(schema.path("enum"), value)) {
            differences.add(place + " is " + value + ", which is not one of " + schema.path("enum"));
        }
        if (schema.has("type") && !isOf(schema.path("type"), value)) {
            differences.add(place + " is " + value + ", which is not of the type " + schema.path("type"));
            return;
        }
        if (value.isArray()) {
            value.forEach(item -> compare(place + "[]", item, schema.path("items")));
        } else if (value.isObject()) {
            value.properties().forEach(field -> compareField(place, field.getKey(), field.getValue(), schema));
            schema.path("required").forEach(name -> {
                if (!value.has(name.asText())) {
                    differences.add(place + " has no " + name.asText());
                }
            });
        }
    }

    private void compareField(String place, String name, JsonNode value, JsonNode schema) {
        JsonNode others = schema.path("additionalProperties");
        if (schema.path("properties").has(name)) {
            compare(place + "." + name, value, schema.path("properties").path(name));
        } else if (others.isObject()) {
            compare(place + "." + name, value, others);
        } else if (!others.asBoolean()) {
            differences.add(place + "." + name + " is not in the schema");
        }
    }

    /**
     * Follows the references, and puts together what is in many schemas.
     */
    private JsonNode resolve(JsonNode written) {
        JsonNode schema = document.resolve(written);
        for (String together : List.of("allOf", "anyOf")) {
            if (schema.has(together)) {
                ObjectNode all = JsonNodeFactory.instance.objectNode();
                schema.path(together).forEach(part -> {
                    JsonNode resolved = resolve(part);
                    if (!"null".equals(resolved.path("type").asText())) {
                        all.setAll((ObjectNode) resolved);
                    }
                });
                return all;
            }
        }
        return schema;
    }

    private static boolean contains(JsonNode values, JsonNode value) {
        for (JsonNode one : values) {
            if (one.equals(value)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOf(JsonNode types, JsonNode value) {
        if (types.isArray()) {
            for (JsonNode type : types) {
                if (isOf(type, value)) {
                    return true;
                }
            }
            return false;
        }
        return switch (types.asText()) {
            case "object" -> value.isObject();
            case "array" -> value.isArray();
            case "string" -> value.isTextual();
            case "integer" -> value.isIntegralNumber();
            case "number" -> value.isNumber();
            case "boolean" -> value.isBoolean();
            default -> false;
        };
    }
}
