package org.janus.modules.device.application.dto;

import jakarta.annotation.Nullable;
import org.janus.modules.device.domain.recognition.DeviceState;

import java.util.UUID;

/**
 * The device of a login.
 *
 * @param newToken what the client has to keep and send with the next logins, {@code null} when it has it already
 * @param trusted  whether the user said that it is theirs alone
 */
public record RecognizedDevice(UUID id, @Nullable String newToken, DeviceState state, boolean trusted) {

    @Override
    public String toString() {
        return "RecognizedDevice[id=" + id + ", state=" + state + ", trusted=" + trusted + "]";
    }
}
