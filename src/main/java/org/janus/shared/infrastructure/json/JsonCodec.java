package org.janus.shared.infrastructure.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Writes and reads the JSON that the application keeps for itself or gives to others. A problem with it is an error of
 * the application, unlike one with what clients send.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class JsonCodec {

    private static final TypeReference<LinkedHashMap<String, Object>> OBJECT = new TypeReference<>() {
    };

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

    /**
     * @return the fields of an object as JSON has them: texts, numbers, booleans, lists and maps
     */
    public Map<String, Object> fieldsOf(Object value) {
        return mapper.convertValue(value, OBJECT);
    }

    /**
     * @param text a JSON object
     */
    public Map<String, Object> fieldsIn(String text) {
        try {
            return mapper.readValue(text, OBJECT);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("A JSON object cannot be read", e);
        }
    }

    /**
     * For what others send.
     *
     * @return nothing when the text is not what it should be
     */
    public <T> Optional<T> tryRead(@Nullable String text, Class<T> type) {
        if (text == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(mapper.readValue(text, type));
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }

    public <T> T read(String text, Class<T> type) {
        try {
            return mapper.readValue(text, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(type.getSimpleName() + " cannot be read from JSON", e);
        }
    }
}
