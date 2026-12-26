package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * What Janus remembers about the devices of the users.
 */
@ConfigMapping(prefix = "janus.security.device")
public interface DeviceProperties {

    /**
     * How many devices of a user Janus knows. A client that never sends its token is another device each time.
     */
    @WithDefault("100")
    int maxPerUser();

    Trust trust();

    /**
     * Logins without the second factor, on the devices that the user chose.
     */
    interface Trust {

        @WithDefault("true")
        boolean enabled();

        @WithDefault("P30D")
        Duration lifetime();
    }
}
