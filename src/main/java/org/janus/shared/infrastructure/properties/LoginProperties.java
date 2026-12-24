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
    Account account();

    /**
     * The mistakes that come from one address, whatever the accounts.
     */
    Address address();

    interface Account {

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
    }

    interface Address {

        /**
         * How many mistakes there may be in the window.
         */
        @WithDefault("20")
        int limit();

        @WithDefault("PT15M")
        Duration window();
    }
}
