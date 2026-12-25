package org.janus.modules.reliability.application.service.command;

import jakarta.validation.ConstraintViolation;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.web.Problem;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Explains why Janus does not do what a message asks for.
 */
final class Refusals {

    private Refusals() {
    }

    static List<FieldError> errorsOf(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream()
                .map(violation -> new FieldError(violation.getPropertyPath().toString(), violation.getMessage()))
                .sorted(Comparator.comparing(FieldError::field))
                .toList();
    }

    /**
     * The same as the API answers.
     */
    static String codeOf(Result<?> refusal) {
        return Problem.of(refusal).code();
    }

    static String reasonOf(Result<?> refusal) {
        if (refusal.getFieldErrors().isEmpty()) {
            return refusal.getError();
        }
        return refusal.getFieldErrors().stream()
                .map(error -> error.field() + " " + error.message())
                .collect(Collectors.joining(", ", refusal.getError() + ": ", ""));
    }
}
