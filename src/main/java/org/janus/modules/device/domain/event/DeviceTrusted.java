package org.janus.modules.device.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A login with this device needs no second factor for a while.
 */
public record DeviceTrusted(UUID userId, UUID deviceId, OffsetDateTime until) implements UserEvent {

    @Override
    public String type() {
        return "device.trusted";
    }
}
