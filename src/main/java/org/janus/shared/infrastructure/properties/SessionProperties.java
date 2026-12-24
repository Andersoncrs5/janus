package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

@ConfigMapping(prefix = "janus.security.session")
public interface SessionProperties {

    /**
     * How long a session lasts, however much it is used. After that the user logs in again.
     */
    @WithDefault("P30D")
    Duration lifetime();

    /**
     * How long a session lasts without being used, which is how long a refresh token is valid.
     */
    @WithDefault("P7D")
    Duration idleTimeout();

    /**
     * The same for a browser whose user did not ask to stay logged in.
     */
    @WithDefault("PT2H")
    Duration browserIdleTimeout();

    /**
     * How many sessions a user may have at the same time. One more ends the least used.
     */
    @WithDefault("10")
    int maxPerUser();

    /**
     * For how long a refresh token that comes back is taken for an accident of the client, which sent it twice.
     */
    @WithDefault("PT10S")
    Duration reuseLeeway();

    /**
     * For how long after a login the user may make sensitive changes without confirming who they are again.
     */
    @WithDefault("PT10M")
    Duration recentLogin();
}
