package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;
import io.smallrye.config.WithName;
import jakarta.validation.constraints.Min;

import java.time.Duration;
import java.util.Optional;

@ConfigMapping(prefix = "janus.security.argon2")
public interface Argon2Properties {

    @WithName("iterations")
    @WithDefault("2")
    int iterations();

    @WithName("memory-kb")
    @WithDefault("65536")
    int memoryKb();

    @WithName("parallelism")
    @WithDefault("1")
    int parallelism();

    /**
     * How many passwords are hashed at the same time, so that a crowd does not take all the memory. As many as there
     * are processors when it is not set.
     */
    Optional<@Min(1) Integer> atOnce();

    /**
     * How long the others wait before they hear that they have to come back later.
     */
    @WithDefault("PT5S")
    Duration patience();
}
