package org.janus.shared.infrastructure.json;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.type.LogicalType;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ext.ContextResolver;
import jakarta.ws.rs.ext.Provider;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Reads the JSON that others send, in requests and in commands. It guesses nothing: a field that does not exist, a
 * number in place of a text or a second object are mistakes, which would otherwise do something else than what the
 * sender wants. {@link JsonCodec} is for what Janus wrote itself.
 */
@Provider
@ApplicationScoped
public class StrictJson implements ContextResolver<ObjectMapper> {

    private final ObjectMapper mapper;

    public StrictJson(ObjectMapper lenient) {
        mapper = lenient.copy()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS)
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .registerModule(new SimpleModule("texts as times")
                        .addDeserializer(OffsetDateTime.class, new TimeInText()));
        mapper.getFactory().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
        refuse(LogicalType.Textual, CoercionInputShape.Integer, CoercionInputShape.Float, CoercionInputShape.Boolean);
        refuse(LogicalType.Boolean, CoercionInputShape.String, CoercionInputShape.EmptyString,
                CoercionInputShape.Integer);
        refuse(LogicalType.Integer, CoercionInputShape.String, CoercionInputShape.EmptyString);
        refuse(LogicalType.Float, CoercionInputShape.String, CoercionInputShape.EmptyString);
        refuse(LogicalType.Enum, CoercionInputShape.EmptyString, CoercionInputShape.Integer);
        refuse(LogicalType.OtherScalar, CoercionInputShape.EmptyString);
        refuse(LogicalType.DateTime, CoercionInputShape.EmptyString);
    }

    /**
     * A number may be seconds or milliseconds, and nobody could tell.
     */
    private static final class TimeInText extends StdDeserializer<OffsetDateTime> {

        private TimeInText() {
            super(OffsetDateTime.class);
        }

        @Override
        public OffsetDateTime deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String text = parser.hasToken(JsonToken.VALUE_STRING) ? parser.getText() : null;
            try {
                if (text != null) {
                    return OffsetDateTime.parse(text);
                }
            } catch (DateTimeParseException problem) {
                JsonMappingException refusal =
                        context.weirdStringException(text, OffsetDateTime.class, "no time with its zone");
                refusal.initCause(problem);
                throw refusal;
            }
            return (OffsetDateTime) context.handleUnexpectedToken(OffsetDateTime.class, parser);
        }
    }

    private void refuse(LogicalType target, CoercionInputShape... shapes) {
        for (CoercionInputShape shape : shapes) {
            mapper.coercionConfigFor(target).setCoercion(shape, CoercionAction.Fail);
        }
    }

    /**
     * The mapper of the requests.
     */
    @Override
    public ObjectMapper getContext(Class<?> type) {
        return mapper;
    }

    /**
     * @return what is wrong with the text when it is no such object, without any part of it
     */
    public <T> Result<T> read(@Nullable String text, Class<T> type) {
        try {
            T value = text == null ? null : mapper.readValue(text, type);
            return value == null ? Result.badRequest("There is no JSON object") : Result.ok(value);
        } catch (MismatchedInputException problem) {
            return Result.invalid("The JSON has an invalid value", errorsOf(problem));
        } catch (JsonProcessingException problem) {
            return Result.badRequest("The text is not valid JSON");
        }
    }

    /**
     * @return nothing when it is not about a field
     */
    public static List<FieldError> errorsOf(MismatchedInputException problem) {
        String field = problem.getPath().stream()
                .map(JsonMappingException.Reference::getFieldName)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("."));
        if (field.isEmpty()) {
            return List.of();
        }
        boolean isUnknown = problem instanceof UnrecognizedPropertyException;
        return List.of(new FieldError(field, isUnknown ? "does not exist" : "Invalid value"));
    }
}
