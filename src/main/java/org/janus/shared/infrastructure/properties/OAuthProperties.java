package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * What applications get from the users who log in to them.
 */
@ConfigMapping(prefix = "janus.security.oauth")
public interface OAuthProperties {

    /**
     * How long an application goes on without the user, however much it is there. After that the user logs in again.
     */
    @WithDefault("P180D")
    Duration offlineLifetime();

    /**
     * How long an application goes on without the user when it does not ask for new tokens.
     */
    @WithDefault("P30D")
    Duration offlineIdleTimeout();

    /**
     * For how long an application may use a refresh token again, because the answer got lost on the way.
     */
    @WithDefault("PT30S")
    Duration reuseLeeway();
}
