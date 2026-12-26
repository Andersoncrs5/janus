package org.janus.shared.infrastructure.security.access;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opens an endpoint to whoever has the permission, whether a person, an API key or an application.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface RequiresPermission {

    /**
     * Slug of the permission.
     */
    String value();

    /**
     * Whether the user must have proved a short while ago who they are, because this opens an account to somebody else
     * or breaks something for good.
     */
    boolean recent() default false;
}
