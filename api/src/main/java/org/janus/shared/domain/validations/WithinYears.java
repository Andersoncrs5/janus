package org.janus.shared.domain.validations;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.OffsetDateTime;

/**
 * Not later than this many years from now. Null is valid, and so is the past: combine with Future.
 */
@Documented
@Constraint(validatedBy = WithinYears.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface WithinYears {

    int value();

    String message() default "must be in the next {value} years";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<WithinYears, OffsetDateTime> {

        private int years;

        @Override
        public void initialize(WithinYears rule) {
            years = rule.value();
        }

        @Override
        public boolean isValid(OffsetDateTime value, ConstraintValidatorContext context) {
            return value == null || !value.isAfter(
                    OffsetDateTime.now(context.getClockProvider().getClock()).plusYears(years));
        }
    }
}
