package org.janus.modules.oauth.domain.login;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What an application wants the user to do before it gets a code (OpenID Connect Core 1.0, section 3.1.2.1, and
 * Initiating User Registration via OpenID Connect 1.0).
 */
public enum Prompt {
    /**
     * Nothing. If the user has to do something, the application gets an error.
     */
    NONE,
    /**
     * Log in, even if they are logged in already.
     */
    LOGIN,
    /**
     * Say again what the application may have.
     */
    CONSENT,
    SELECT_ACCOUNT,
    /**
     * Create an account.
     */
    CREATE;

    public String getValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return whether an application may ask for these things at the same time
     */
    public static boolean areValid(Set<String> values) {
        return Arrays.stream(values()).map(Prompt::getValue).collect(Collectors.toSet()).containsAll(values)
                && (values.size() < 2 || !values.contains(NONE.getValue()));
    }
}
