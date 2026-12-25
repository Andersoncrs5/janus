package org.janus.shared.domain.validations;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The letters of any language, numbers and a few signs. Without {@code @}, because nobody should look like the e-mail
 * address of somebody else. Null is valid.
 */
@Pattern(regexp = "[\\p{L}\\p{M}\\p{N}._-]+", message = "must have only letters, numbers and . _ -")
@Size(max = 100)
@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface Username {

    String message() default "must be a user name";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
