package org.janus.shared.domain.enums;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Optional;

/**
 * An enum whose constants have a name of their own outside of the code: in the database, in an address or in a token.
 * The name of a constant may change, but not its value, because others keep it.
 */
public interface EnumValue {

    String getValue();

    static <E extends Enum<E> & EnumValue> Optional<E> find(Class<E> type, @Nullable String value) {
        return Arrays.stream(type.getEnumConstants())
                .filter(constant -> constant.getValue().equals(value))
                .findFirst();
    }

    /**
     * For what Janus wrote. Whoever reads what somebody else wrote needs {@link #find}.
     *
     * @throws IllegalArgumentException if no constant has the value
     */
    static <E extends Enum<E> & EnumValue> E of(Class<E> type, @Nullable String value) {
        return find(type, value).orElseThrow(() ->
                new IllegalArgumentException("Unknown " + type.getSimpleName() + ": " + value));
    }
}
