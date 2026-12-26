package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * How patient Janus is with other systems.
 */
@ConfigMapping(prefix = "janus.outbound")
public interface OutboundProperties {

    /**
     * How long a request may take, with all of its answer.
     */
    @WithDefault("PT10S")
    Duration timeout();

    /**
     * How long nobody asks a system that did not work the last times.
     */
    @WithDefault("PT30S")
    Duration pause();
}
