package org.janus.modules.device.domain.event;

import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The user logged in with a device for the first time.
 */
public record DeviceRegistered(UUID userId, UUID deviceId, DevicePlatform platform) implements UserEvent {

    @Override
    public String type() {
        return "device.registered";
    }
}
