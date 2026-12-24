package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;
import java.util.Optional;

@ConfigMapping(prefix = "janus.security.signing-keys")
public interface SigningKeyProperties {

    /**
     * How long a key signs before another one replaces it. Nothing is done when it is empty.
     */
    @WithDefault("P90D")
    Optional<Duration> rotateEvery();

    /**
     * How long a new key is published before it signs, so that whoever verifies tokens already knows it by then.
     */
    @WithDefault("P1D")
    Duration publishAhead();

    /**
     * How long a key stays published after another one took its place: more than any token that it signed lasts.
     */
    @WithDefault("P1D")
    Duration keepFor();

    /**
     * How often each node looks for the changes of the others.
     */
    @WithDefault("PT1M")
    Duration refreshInterval();
}
