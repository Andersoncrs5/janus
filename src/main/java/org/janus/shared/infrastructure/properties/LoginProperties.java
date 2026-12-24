package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;

/**
 * What slows down somebody who guesses passwords.
 */
@ConfigMapping(prefix = "janus.security.login")
public interface LoginProperties {

    /**
     * The mistakes with one account, wherever they come from. The right password forgets them.
     */
    BackoffProperties account();

    /**
     * The mistakes that come from one address, whatever the accounts.
     */
    RateLimitProperties address();

    /**
     * How long after the password the user may give the second factor.
     */
    @WithDefault("PT5M")
    Duration secondFactorTimeout();

    /**
     * Whether only who confirmed the e-mail may log in.
     */
    @WithDefault("false")
    boolean requireVerifiedEmail();
}
