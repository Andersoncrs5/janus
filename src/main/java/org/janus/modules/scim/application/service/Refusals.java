package org.janus.modules.scim.application.service;

import jakarta.validation.Validator;
import org.janus.modules.scim.domain.resource.ScimProblem;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;

import java.util.List;

import static java.util.stream.Collectors.joining;

/**
 * What the rest of Janus refuses, in the words of the protocol.
 */
final class Refusals {

    private static final int BAD_REQUEST = 400;
    private static final int CONFLICT = 409;

    private Refusals() {
    }

    static <T> Result<T> translate(Result<T> result) {
        return switch (result.getStatus()) {
            case BAD_REQUEST -> result.getCode() != null && ScimProblem.of(result.getCode()).isPresent()
                    ? result
                    : ScimProblem.INVALID_VALUE.because(reasonOf(result));
            case CONFLICT -> taken(result.getError());
            default -> result;
        };
    }

    static <T> Result<T> taken(String detail) {
        return Result.<T>conflict(detail).withCode(ScimProblem.UNIQUENESS.getValue());
    }

    private static String reasonOf(Result<?> result) {
        return result.getFieldErrors().isEmpty() ? result.getError() : sentence(result.getFieldErrors());
    }

    /**
     * @return a problem that says what is wrong with each value, or the value when it is fine
     */
    static <T> Result<T> check(Validator validator, T value) {
        List<FieldError> errors = validator.validate(value).stream()
                .map(violation -> new FieldError(violation.getPropertyPath().toString(), violation.getMessage()))
                .toList();
        return errors.isEmpty() ? Result.ok(value) : ScimProblem.INVALID_VALUE.because(sentence(errors));
    }

    private static String sentence(List<FieldError> errors) {
        return errors.stream().map(error -> error.field() + " " + error.message()).sorted().collect(joining(", "));
    }
}
