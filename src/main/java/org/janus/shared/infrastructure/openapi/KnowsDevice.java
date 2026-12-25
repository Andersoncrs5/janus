package org.janus.shared.infrastructure.openapi;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an endpoint that recognizes the device of the user by the headers of the request, so that the description of
 * the API has them. Two parameters that only are references cannot stand on a method: the second one gets lost.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface KnowsDevice {
}
