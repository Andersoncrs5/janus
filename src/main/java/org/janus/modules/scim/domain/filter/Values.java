package org.janus.modules.scim.domain.filter;

import org.janus.modules.scim.domain.schema.AttributeType;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;

/**
 * What the values of an attribute are here. Some systems write {@code "True"} where the protocol wants {@code true}.
 */
public final class Values {

    private Values() {
    }

    /**
     * @return nothing when an attribute of this type has no such value
     */
    public static Optional<Object> read(AttributeType type, Object value) {
        return switch (type) {
            case BOOLEAN -> value instanceof Boolean ? Optional.of(value) : booleanOf(value);
            case DATE_TIME -> value instanceof String text ? momentOf(text) : Optional.empty();
            case STRING, REFERENCE -> value instanceof String ? Optional.of(value) : Optional.empty();
            case COMPLEX -> Optional.empty();
        };
    }

    private static Optional<Object> booleanOf(Object value) {
        return switch (value.toString().toLowerCase(Locale.ROOT)) {
            case "true" -> Optional.of(true);
            case "false" -> Optional.of(false);
            default -> Optional.empty();
        };
    }

    private static Optional<Object> momentOf(String text) {
        try {
            return Optional.of(OffsetDateTime.parse(text));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
