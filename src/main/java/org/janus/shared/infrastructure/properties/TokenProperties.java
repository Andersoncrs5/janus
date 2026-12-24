package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

@ConfigMapping(prefix = "janus.security.token")
public interface TokenProperties {

    /**
     * Who issues the tokens: the public address of the installation.
     */
    String issuer();

    /**
     * Who the tokens of the sessions are for: this API.
     */
    @WithDefault("janus")
    String audience();

    @WithDefault("PT15M")
    Duration accessLifetime();

    /**
     * How much the clocks of different machines may differ.
     */
    @WithDefault("PT30S")
    Duration clockSkew();
}
