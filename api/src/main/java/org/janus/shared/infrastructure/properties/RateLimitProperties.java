package org.janus.shared.infrastructure.properties;

import io.smallrye.config.WithDefault;
import org.janus.shared.domain.throttle.RateLimit;

import java.time.Duration;

/**
 * The numbers of a {@link RateLimit}.
 */
public interface RateLimitProperties {

    /**
     * How many attempts there may be in the window.
     */
    @WithDefault("20")
    int limit();

    @WithDefault("PT15M")
    Duration window();

    static RateLimit policyOf(RateLimitProperties properties) {
        return new RateLimit(properties.limit(), properties.window());
    }
}
