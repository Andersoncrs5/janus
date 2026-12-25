package org.janus.support.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The contract of the messages in Kafka, which compares them with their JSON Schema.
 */
public final class EventDocument {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final EventDocument CURRENT = new EventDocument();

    private final Map<String, Schema> messages = new HashMap<>();
    private final Map<String, Schema> data = new HashMap<>();

    private EventDocument() {
        JsonNode components = readFile().path("components");
        close(components);
        SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
        components.path("messages").properties().forEach(message -> {
            String payload = "/messages/" + message.getKey() + "/payload";
            Schema ofMessage = registry.getSchema(schemaAt(components, payload));
            Schema ofData = registry.getSchema(schemaAt(components, payload + "/properties/data"));
            message.getValue().at("/payload/properties/type/enum").forEach(type -> {
                messages.put(type.asText(), ofMessage);
                data.put(type.asText(), ofData);
            });
        });
    }

    public static EventDocument read() {
        return CURRENT;
    }

    private static JsonNode readFile() {
        try {
            return JSON.valueToTree(new Yaml().load(Files.readString(Path.of("src/main/resources/META-INF/asyncapi.yaml"))));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Who gets the messages has to ignore fields that are not in the contract, but Janus may not send any.
     */
    private static void close(JsonNode node) {
        if (node instanceof ObjectNode schema && schema.path("properties").isObject()
                && "object".equals(schema.path("type").asText()) && !schema.has("additionalProperties")) {
            schema.put("additionalProperties", false);
        }
        if (node instanceof ObjectNode schema && "email".equals(schema.path("format").asText())) {
            // The validator only knows the domains of the internet, and the first user is admin@janus.local
            schema.remove("format");
        }
        node.forEach(EventDocument::close);
    }

    private static JsonNode schemaAt(JsonNode components, String place) {
        ObjectNode schema = JSON.createObjectNode();
        schema.put("$ref", "#/components" + place);
        schema.set("components", components);
        return schema;
    }

    /**
     * @param type with {@code org.janus.} in front
     */
    public boolean describes(String type) {
        return messages.containsKey(type);
    }

    /**
     * @return whether the message has a type of the contract. Tests make some up, and send some that nobody can read
     */
    public boolean hasTypeOf(String message) {
        return message.startsWith("{") && describes(parse(message).path("type").asText());
    }

    /**
     * @return where a whole message is not as its schema says
     */
    public List<String> differencesOf(String message) {
        JsonNode event = parse(message);
        return find(messages, event.path("type").asText(), event);
    }

    /**
     * @return where only what an event says is not as its schema says
     */
    public List<String> differencesOfData(String type, String text) {
        return find(data, type, parse(text));
    }

    private static List<String> find(Map<String, Schema> schemas, String type, JsonNode value) {
        Schema schema = schemas.get(type);
        if (schema == null) {
            return List.of("There is no type " + type);
        }
        return schema.validate(value, context -> context
                        .executionConfig(config -> config.formatAssertionsEnabled(true))).stream()
                .map(error -> type + " " + error.getInstanceLocation() + ": " + error.getMessage())
                .toList();
    }

    private static JsonNode parse(String text) {
        try {
            return JSON.readTree(text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
