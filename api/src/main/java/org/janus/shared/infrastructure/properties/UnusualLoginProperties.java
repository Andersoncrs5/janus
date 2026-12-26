package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * When a login is not as the user always does it.
 */
@ConfigMapping(prefix = "janus.security.unusual-login")
public interface UnusualLoginProperties {

    @WithDefault("true")
    boolean enabled();

    /**
     * For how long Janus knows a place and a program after their last use.
     */
    @WithDefault("P90D")
    Duration memory();

    /**
     * How many wrong passwords or codes in a row are not a mistake of the user anymore.
     */
    @WithDefault("5")
    int failures();

    /**
     * How long before the login the failures count.
     */
    @WithDefault("PT1H")
    Duration failuresWithin();
}
