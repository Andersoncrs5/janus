package org.janus.shared.domain.database;

import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Turns the database rules a write may break into results the API can explain.
 */
public final class ConstraintErrors {

    private ConstraintErrors() {
    }

    /**
     * @param errors result to return for each constraint, by its exact name
     */
    public static <T> Result<T> guard(Supplier<Result<T>> write, Map<String, Result<T>> errors) {
        try {
            return write.get();
        } catch (DataIntegrityViolationException e) {
            return e.getConstraint().map(errors::get).orElseGet(() -> explain(e));
        }
    }

    /**
     * Generic explanation, used when the constraint has no message of its own.
     */
    public static <T> Result<T> explain(DataIntegrityViolationException e) {
        return switch (e.getKind()) {
            case UNIQUE -> Result.conflict("A record with this unique value already exists");
            case FOREIGN_KEY -> Result.conflict("Referenced resource does not exist or is currently in use");
            case NOT_NULL -> Result.badRequest("Required field '" + e.getColumn().orElse("unknown") + "' is missing");
            case CHECK -> Result.badRequest("Operation violated database validation rules");
            case INVALID -> Result.badRequest("A value is too long or has an invalid format");
            case OTHER -> Result.badRequest("The data was rejected by the database");
        };
    }
}
