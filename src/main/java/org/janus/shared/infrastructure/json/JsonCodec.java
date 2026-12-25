package org.janus.shared.infrastructure.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.Map;

/**
 * Writes and reads the JSON that the application keeps for itself or gives to others. A problem with it is an error of
 * the application, unlike one with what clients send.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class JsonCodec {

    private final ObjectMapper mapper;

    public String write(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(value.getClass().getSimpleName() + " cannot be written as JSON", e);
        }
    }

    /**
     * @param fields that come after the ones of the value
     */
    public String write(Object value, Map<String, ?> fields) {
        ObjectNode object = mapper.valueToTree(value);
        fields.forEach((name, field) -> object.set(name, mapper.valueToTree(field)));
        return write(object);
    }

    public <T> T read(String text, Class<T> type) {
        try {
            return mapper.readValue(text, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(type.getSimpleName() + " cannot be read from JSON", e);
        }
    }
}
