package org.janus.modules.passkey.domain.ceremony;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.enums.EnumValue;

/**
 * What a user does with a passkey. The name is the one of WebAuthn.
 */
@Getter
@RequiredArgsConstructor
public enum Ceremony implements EnumValue {
    /** Makes a new one. */
    REGISTRATION("registration"),
    /** Proves who they are with one. */
    AUTHENTICATION("authentication");

    private final String value;
}
