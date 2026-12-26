package org.janus.shared.domain.database;

import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("ConstraintErrors")
class ConstraintErrorsTest {

    private static final Map<String, Result<String>> ERRORS = Map.of(
            "uk_roles_name", Result.conflict("Name taken"),
            "uk_roles_name_active", Result.conflict("Active name taken"));

    private static Supplier<Result<String>> violating(Kind kind, String constraint, String column) {
        return () -> {
            throw new DataIntegrityViolationException(kind, constraint, column, "secret detail", null);
        };
    }

    @Test
    @DisplayName("returns what the write returned when no rule is broken")
    void passesResultThrough() {
        Result<String> expected = Result.created("ok");

        assertThat(ConstraintErrors.guard(() -> expected, ERRORS)).isSameAs(expected);
    }

    @Test
    @DisplayName("matches the constraint by its exact name, not by a common prefix")
    void matchesExactName() {
        Result<String> result = ConstraintErrors.guard(violating(Kind.UNIQUE, "uk_roles_name_active", null), ERRORS);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getError()).isEqualTo("Active name taken");
    }

    @ParameterizedTest(name = "{0} -> {2}")
    @CsvSource(nullValues = "-", value = {
            "UNIQUE,      -,     409, A record with this unique value already exists",
            "FOREIGN_KEY, -,     409, Referenced resource does not exist or is currently in use",
            "NOT_NULL,    email, 400, Required field 'email' is missing",
            "CHECK,       -,     400, Operation violated database validation rules",
            "INVALID,     -,     400, A value is too long or has an invalid format",
            "OTHER,       -,     400, The data was rejected by the database",
    })
    @DisplayName("explains an unmapped violation by its kind and never shows database details")
    void explainsUnmappedViolation(Kind kind, String column, int status, String message) {
        Result<String> result = ConstraintErrors.guard(violating(kind, "ck_other", column), ERRORS);

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatus()).isEqualTo(status);
        assertThat(result.getError()).isEqualTo(message);
    }

    @Test
    @DisplayName("lets every other exception reach the caller")
    void doesNotHideOtherExceptions() {
        OptimisticLockException stale = new OptimisticLockException("stale");

        assertThatThrownBy(() -> ConstraintErrors.guard(() -> {
            throw stale;
        }, ERRORS)).isSameAs(stale);
    }
}
