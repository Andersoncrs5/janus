package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

@ConfigMapping(prefix = "janus.idempotency")
public interface IdempotencyProperties {

    /**
     * How long the answer to a request is kept for its repetitions.
     */
    @WithDefault("PT24H")
    Duration retention();

    /**
     * How long a request may run before its key is given to a repetition, in case the node that ran it died.
     */
    @WithDefault("PT1M")
    Duration timeout();
}
