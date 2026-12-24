package org.janus.shared.domain.result;

/**
 * What is wrong with a field of the input.
 */
public record FieldError(String field, String message) {
}
