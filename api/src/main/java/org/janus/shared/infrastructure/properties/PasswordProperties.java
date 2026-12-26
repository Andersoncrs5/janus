package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * What a password must be like.
 */
@ConfigMapping(prefix = "janus.security.password")
public interface PasswordProperties {

    @WithDefault("12")
    int minLength();

    /**
     * The endpoints refuse more than 128 characters in any case.
     */
    @WithDefault("128")
    int maxLength();

    /**
     * How hard to guess, from 0 (anything goes) to 4 (safe even when somebody has the hash).
     */
    @WithDefault("3")
    int minStrength();

    /**
     * How many of the last passwords of a user cannot be used again, the current one included.
     */
    @WithDefault("5")
    int history();
}
