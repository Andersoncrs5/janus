package org.janus.shared.infrastructure.properties;

import io.smallrye.config.WithDefault;
import org.janus.shared.domain.throttle.Backoff;

import java.time.Duration;

/**
 * The numbers of a {@link Backoff}.
 */
public interface BackoffProperties {

    /**
     * How many mistakes there may be before the first wait.
     */
    @WithDefault("5")
    int freeAttempts();

    /**
     * How long the first wait is. Each one after it is twice as long as the one before.
     */
    @WithDefault("PT30S")
    Duration firstDelay();

    @WithDefault("PT15M")
    Duration maxDelay();

    /**
     * How long after the last mistake they do not count anymore.
     */
    @WithDefault("P1D")
    Duration forgetAfter();

    static Backoff policyOf(BackoffProperties properties) {
        return new Backoff(
                properties.freeAttempts(), properties.firstDelay(), properties.maxDelay(), properties.forgetAfter());
    }
}
