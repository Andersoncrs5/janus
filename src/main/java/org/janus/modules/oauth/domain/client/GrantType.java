package org.janus.modules.oauth.domain.client;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

/**
 * How an application gets tokens.
 */
@Getter
@RequiredArgsConstructor
public enum GrantType implements EnumValue {
    /** With the login of a user. */
    AUTHORIZATION_CODE("authorization_code"),
    /** With what it kept from the login of a user. */
    REFRESH_TOKEN("refresh_token"),
    /** With its own secret, to act for itself. */
    CLIENT_CREDENTIALS("client_credentials");

    private final String value;
}
