package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

@ConfigMapping(prefix = "janus.security.api-key")
public interface ApiKeyProperties {

    /**
     * How long a key works when nobody chooses.
     */
    @WithDefault("P90D")
    Duration defaultLifetime();

    /**
     * No key works for longer than this. There are no keys that last forever, because nobody remembers them.
     */
    @WithDefault("P365D")
    Duration maxLifetime();

    @WithDefault("25")
    int maxPerUser();

    /**
     * How long before a key stops working its owner gets an e-mail about it.
     */
    @WithDefault("P7D")
    Duration warnAhead();
}
