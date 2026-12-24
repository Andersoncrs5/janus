package org.janus.modules.passkey.domain.ceremony;

/**
 * What a user does with a passkey. The name is the one of WebAuthn.
 */
public enum Ceremony {
    /** Makes a new one. */
    REGISTRATION,
    /** Proves who they are with one. */
    AUTHENTICATION
}
