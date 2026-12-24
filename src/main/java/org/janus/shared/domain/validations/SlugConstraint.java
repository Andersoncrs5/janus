package org.janus.shared.domain.validations;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Lowercase words separated by single hyphens. Null is valid: combine with NotNull when the slug is required.
 */
@Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*")
@ReportAsSingleViolation
@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface SlugConstraint {

    String message() default "must have only lowercase letters, numbers and single hyphens";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
