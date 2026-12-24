package org.janus.modules.passkey.domain.ceremony;

/**
 * What an authenticator says when somebody uses a passkey.
 */
public record PasskeyUse(long signCount, boolean backedUp) {
}
