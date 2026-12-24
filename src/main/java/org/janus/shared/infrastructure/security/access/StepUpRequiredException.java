package org.janus.shared.infrastructure.security.access;

import lombok.Getter;

import java.time.Duration;

/**
 * The user logged in too long ago for what they want to do now.
 */
@Getter
public class StepUpRequiredException extends RuntimeException {

    /**
     * How long ago the login may have been.
     */
    private final Duration maxAge;

    public StepUpRequiredException(Duration maxAge) {
        super("The login is older than " + maxAge);
        this.maxAge = maxAge;
    }
}
