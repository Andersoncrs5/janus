package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * How an operator may act as a user.
 */
@ConfigMapping(prefix = "janus.security.impersonation")
public interface ImpersonationProperties {

    @WithDefault("true")
    boolean enabled();

    @WithDefault("PT15M")
    Duration lifetime();

    /**
     * Whether the user hears about it when it happens.
     */
    @WithDefault("true")
    boolean tellUser();
}
