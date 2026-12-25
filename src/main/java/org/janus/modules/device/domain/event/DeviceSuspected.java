package org.janus.modules.device.domain.event;

import org.janus.modules.device.domain.recognition.DeviceSuspicion;
import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * Something happened that looks like somebody else has the device, or a copy of what it knows.
 */
public record DeviceSuspected(UUID userId, UUID deviceId, DeviceSuspicion reason) implements UserEvent {

    @Override
    public String type() {
        return "device.suspected";
    }
}
