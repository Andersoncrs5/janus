package org.janus.modules.device.domain.recognition;

/**
 * Why a device may not be in the hands of the user alone.
 */
public enum DeviceSuspicion {
    /** Another program has its token. */
    COPIED_TOKEN,
    /** It has the token of a device that the user threw out. */
    REVOKED_TOKEN,
    /** Another program has the refresh token of its session. */
    COPIED_SESSION
}
