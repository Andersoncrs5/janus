package org.janus.modules.oauth.domain.login;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What an application wants the user to do before it gets a code (OpenID Connect Core 1.0, section 3.1.2.1, and
 * Initiating User Registration via OpenID Connect 1.0).
 */
@Getter
@RequiredArgsConstructor
public enum Prompt implements EnumValue {
    /**
     * Nothing. If the user has to do something, the application gets an error.
     */
    NONE("none"),
    /**
     * Log in, even if they are logged in already.
     */
    LOGIN("login"),
    /**
     * Say again what the application may have.
     */
    CONSENT("consent"),
    SELECT_ACCOUNT("select_account"),
    /**
     * Create an account.
     */
    CREATE("create");

    private final String value;

    /**
     * @return whether an application may ask for these things at the same time
     */
    public static boolean areValid(Set<String> values) {
        return Arrays.stream(values()).map(Prompt::getValue).collect(Collectors.toSet()).containsAll(values)
                && (values.size() < 2 || !values.contains(NONE.getValue()));
    }
}
