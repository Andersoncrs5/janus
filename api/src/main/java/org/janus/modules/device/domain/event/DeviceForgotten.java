package org.janus.modules.device.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * Janus does not know the device anymore: its sessions end.
 */
public record DeviceForgotten(UUID userId, UUID deviceId) implements UserEvent {

    @Override
    public String type() {
        return "device.forgotten";
    }
}
