package org.janus.shared.domain.filter;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import org.hibernate.validator.constraintvalidation.HibernateConstraintValidatorContext;
import org.janus.shared.domain.page.SortColumn;
import org.janus.shared.domain.page.SortOrder;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A list may be sorted by the columns of this enum, and by nothing else.
 */
@Documented
@Constraint(validatedBy = SortableBy.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface SortableBy {

    Class<? extends SortColumn> value();

    String message() default "{problem}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<SortableBy, PageFilterDTO> {

        private SortColumn any;

        @Override
        public void initialize(SortableBy annotation) {
            any = annotation.value().getEnumConstants()[0];
        }

        @Override
        public boolean isValid(PageFilterDTO filter, ConstraintValidatorContext context) {
            try {
                SortOrder.parse(filter.getOrders(), any);
                return true;
            } catch (IllegalArgumentException problem) {
                context.disableDefaultConstraintViolation();
                // As a parameter, because what somebody wrote must not become a part of the template
                context.unwrap(HibernateConstraintValidatorContext.class)
                        .addMessageParameter("problem", problem.getMessage())
                        .buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                        .addPropertyNode("orders")
                        .addConstraintViolation();
                return false;
            }
        }
    }
}
