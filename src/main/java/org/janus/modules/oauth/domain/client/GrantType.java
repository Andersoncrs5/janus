package org.janus.modules.oauth.domain.client;

/**
 * How an application gets tokens.
 */
public enum GrantType {
    /** With the login of a user. */
    AUTHORIZATION_CODE,
    /** With what it kept from the login of a user. */
    REFRESH_TOKEN,
    /** With its own secret, to act for itself. */
    CLIENT_CREDENTIALS
}
