package org.janus.shared.domain.validations;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import org.janus.shared.domain.client.Network;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * One address, or a network in CIDR notation. Null is valid: combine with NotNull when it is required.
 */
@Documented
@Constraint(validatedBy = NetworkConstraint.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface NetworkConstraint {

    String message() default "must be an address, such as 203.0.113.7, or a network, such as 203.0.113.0/24";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<NetworkConstraint, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || Network.parse(value).isPresent();
        }
    }
}
