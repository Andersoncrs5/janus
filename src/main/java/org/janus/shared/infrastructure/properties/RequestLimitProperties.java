package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import jakarta.validation.constraints.Min;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * How many requests Janus takes. Each instance counts the ones that it gets.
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

    interface PerMinute {

        @Min(1)
        int limit();

        @WithDefault("PT1M")
        Duration window();
    }
}
