package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.net.URI;
import java.time.Duration;

/**
 * The links that go by e-mail.
 */
@ConfigMapping(prefix = "janus.links")
public interface LinkProperties {

    /**
     * The page where the user chooses another password. The link adds a token to it.
     */
    URI resetPasswordPage();

    @WithDefault("PT30M")
    Duration resetPasswordLifetime();

    /**
     * How many links people at one address may ask for, whatever the accounts.
     */
    RateLimitProperties address();

    /**
     * How many links one user may get in an hour, whoever asks for them.
     */
    @WithDefault("5")
    int maxPerHour();
}
