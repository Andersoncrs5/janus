package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import jakarta.validation.constraints.Min;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * How many requests Janus takes. All instances count together when they have a Redis, and otherwise each one counts the
 * ones that it gets.
 */
@ConfigMapping(prefix = "janus.rate-limits")
public interface RequestLimitProperties {

    @WithDefault("true")
    boolean enabled();

    /**
     * What comes from one address, or from one network with IPv6.
     */
    PerMinute address();

    /**
     * What one address does to get in: passwords, codes, passkeys, links and new accounts.
     */
    PerMinute signIn();

    /**
     * What a user, an API key or an application does, wherever it comes from.
     */
    PerMinute caller();

    /**
     * Addresses and networks that may send as much as they want, such as a gateway that asks for many others.
     */
    Optional<List<String>> exempt();

    Shared shared();

    /**
     * How the instances count together. Where Redis is comes from {@code quarkus.redis}.
     */
    interface Shared {

        /**
         * How long a request waits for Redis, each time.
         */
        @WithDefault("PT0.1S")
        Duration timeout();

        /**
         * How often to ask again when Redis did not answer.
         */
        @Min(0)
        @WithDefault("1")
        int retries();

        /**
         * How long nobody asks Redis when it does not work.
         */
        @WithDefault("PT10S")
        Duration pause();

        /**
         * How the keys start. It needs another one when two systems share a Redis.
         */
        @WithDefault("janus:limits:")
        String prefix();
    }

    interface PerMinute {

        @Min(1)
        int limit();

        @WithDefault("PT1M")
        Duration window();
    }
}
