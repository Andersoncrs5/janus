package org.janus.shared.infrastructure.security.access;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opens an endpoint to any user who logged in, because it only deals with what is theirs. API keys and applications
 * that act for a user do not get in.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface RequiresSession {

    /**
     * Whether the user must have proved a short while ago who they are, because nobody else may do this with a device
     * that was left open or with a stolen token.
     */
    boolean recent() default false;
}
