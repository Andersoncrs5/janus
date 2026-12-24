package org.janus.modules.oauth.domain.client;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * How an application gets tokens.
 */
public enum GrantType {
    /** With the login of a user. */
    AUTHORIZATION_CODE,
    /** With what it kept from the login of a user. */
    REFRESH_TOKEN,
    /** With its own secret, to act for itself. */
    CLIENT_CREDENTIALS;

    public String getValue() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param name as the standard writes it, such as {@code client_credentials}
     */
    public static Optional<GrantType> parse(String name) {
        return Arrays.stream(values()).filter(type -> type.getValue().equals(name)).findFirst();
    }
}
