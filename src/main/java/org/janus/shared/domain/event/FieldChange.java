package org.janus.shared.domain.event;

import jakarta.annotation.Nullable;

/**
 * A field of a record that has another value now.
 *
 * @param from what it was, as JSON has it
 * @param to   what it is
 */
public record FieldChange(String field, @Nullable Object from, @Nullable Object to) {
}
