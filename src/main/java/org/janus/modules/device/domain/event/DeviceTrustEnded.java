package org.janus.modules.device.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * A login with this device needs the second factor again.
 */
public record DeviceTrustEnded(UUID userId, UUID deviceId) implements UserEvent {

    @Override
    public String type() {
        return "device.trust-ended";
    }
}
