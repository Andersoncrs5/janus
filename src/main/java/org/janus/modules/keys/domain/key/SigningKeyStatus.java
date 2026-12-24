package org.janus.modules.keys.domain.key;

public enum SigningKeyStatus {
    /** Published, so that who verifies tokens knows it before it starts to sign. */
    NEXT,
    /** Signs the new tokens. */
    CURRENT,
    /** Another key took its place, and it verifies the tokens that it signed until they expire. */
    RETIRING,
    /** Its tokens expired. */
    EXPIRED,
    /** Its tokens are not accepted anymore. */
    REVOKED
}
