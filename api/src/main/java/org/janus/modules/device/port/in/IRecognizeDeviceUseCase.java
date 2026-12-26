package org.janus.modules.device.port.in;

import jakarta.annotation.Nullable;
import org.janus.modules.device.application.dto.RecognizedDevice;
import org.janus.modules.device.domain.recognition.DeviceSuspicion;
import org.janus.shared.domain.client.ClientInfo;

import java.util.UUID;

/**
 * Tells which device a client is, by the token that the device got at its first login.
 */
public interface IRecognizeDeviceUseCase {

    /**
     * Finds the device of somebody who just logged in, or takes it in when it is another one.
     */
    RecognizedDevice execute(UUID userId, ClientInfo client);

    /**
     * Records that the device is still in use.
     *
     * @param id {@code null} when nobody knows which one it is
     */
    void see(@Nullable UUID id, ClientInfo client);

    /**
     * Records that somebody else may have the device, or a copy of what it knows. Nobody trusts it from then on.
     *
     * @param id {@code null} when nobody knows which one it is
     */
    void suspect(@Nullable UUID id, DeviceSuspicion reason);
}
