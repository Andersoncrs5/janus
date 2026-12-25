package org.janus.shared.domain.filter;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import org.janus.shared.domain.validations.SingleLine;
import org.janus.shared.domain.validations.Texts;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The parameters of a filter fit together: nothing starts after it ends, and each text is as long as its
 * {@link TextMatch} needs it.
 */
@Documented
@Inherited
@Constraint(validatedBy = ConsistentFilter.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ConsistentFilter {

    String message() default "the parameters do not fit together";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ConsistentFilter, Object> {

        @Override
        public boolean isValid(Object filter, ConstraintValidatorContext context) {
            context.disableDefaultConstraintViolation();
            FilterParameters parameters = FilterParameters.of(filter.getClass());
            boolean valid = true;
            for (String name : parameters.names()) {
                String problem = null;
                if (parameters.read(filter, name) instanceof String text && !Texts.isSingleLine(text)) {
                    problem = SingleLine.MESSAGE;
                } else if (name.endsWith(FilterParameters.MIN)) {
                    problem = problemOfRange(filter, name, parameters);
                } else if (name.endsWith(FilterParameters.MATCH)) {
                    problem = problemOfText(filter, name, parameters);
                }
                if (problem != null) {
                    context.buildConstraintViolationWithTemplate(problem)
                            .addPropertyNode(name.endsWith(FilterParameters.MATCH) ? baseOf(name) : name)
                            .addConstraintViolation();
                    valid = false;
                }
            }
            return valid;
        }

        private static String problemOfRange(Object filter, String min, FilterParameters parameters) {
            String max = baseOf(min) + FilterParameters.MAX;
            Object from = parameters.read(filter, min);
            Object to = parameters.read(filter, max);
            return from == null || to == null || compare(from, to) <= 0 ? null : "must not be more than " + max;
        }

        private static String problemOfText(Object filter, String match, FilterParameters parameters) {
            TextMatch mode = (TextMatch) parameters.read(filter, match);
            String text = (String) parameters.read(filter, baseOf(match));
            return mode == null || mode.accepts(text)
                    ? null
                    : "needs at least " + mode.getMinLength() + " characters for " + mode;
        }

        private static String baseOf(String name) {
            return name.substring(0, name.lastIndexOf('_'));
        }

        @SuppressWarnings("unchecked")
        private static <T extends Comparable<T>> int compare(Object from, Object to) {
            return ((T) from).compareTo((T) to);
        }
    }
}
