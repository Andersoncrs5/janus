package org.janus.modules.device.domain.recognition;

/**
 * What Janus thinks of the device of a login.
 */
public enum DeviceState {
    /** The user never logged in with it. */
    NEW,
    KNOWN,
    /** It has the token of a device, and is another one: somebody copied the token. */
    COPIED,
    /** It has the token of a device that the user threw out. */
    REVOKED
}
