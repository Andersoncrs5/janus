package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

@ConfigMapping(prefix = "janus.dead-letters.warnings")
public interface DeadLetterWarningProperties {

    /**
     * Whether the operators are told when something could not be delivered.
     */
    @WithDefault("true")
    boolean enabled();

    /**
     * How long after a warning the next one may come. Until then the letters gather for it.
     */
    @WithDefault("PT1H")
    Duration atMostEvery();
}
