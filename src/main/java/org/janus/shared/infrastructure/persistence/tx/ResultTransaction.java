package org.janus.shared.infrastructure.persistence.tx;

import jakarta.enterprise.util.Nonbinding;
import jakarta.interceptor.InterceptorBinding;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@InterceptorBinding
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ResultTransaction {

    /**
     * What the call changed stays although it returns a failure, such as the record of something that was used twice.
     */
    @Nonbinding
    boolean keepsRefusals() default false;
}
