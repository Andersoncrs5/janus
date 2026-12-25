package org.janus.modules.device.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The user threw the device out: its sessions end.
 */
public record DeviceRevoked(UUID userId, UUID deviceId) implements UserEvent {

    @Override
    public String type() {
        return "device.revoked";
    }
}
