package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;

@ConfigMapping(prefix = "janus.events")
public interface EventProperties {

    /**
     * Whether other systems are told, through Kafka, about what happens here.
     */
    boolean enabled();
}
