package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

@ConfigMapping(prefix = "janus.telemetry")
public interface TelemetryProperties {

    /**
     * Which part of the requests has its trace told to the collector, from 0 (none) to 1 (all).
     */
    @WithDefault("1.0")
    @DecimalMin("0")
    @DecimalMax("1")
    double tracedRequests();
}
