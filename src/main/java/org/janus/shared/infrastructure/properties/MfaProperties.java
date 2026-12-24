package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "janus.security.mfa")
public interface MfaProperties {

    /**
     * The name that the authenticator apps show next to the codes.
     */
    @WithDefault("Janus")
    String issuerName();

    /**
     * The mistakes with the codes of one user. The right code forgets them.
     */
    BackoffProperties codes();

    /**
     * How many recovery codes a user gets.
     */
    @WithDefault("10")
    int recoveryCodes();
}
