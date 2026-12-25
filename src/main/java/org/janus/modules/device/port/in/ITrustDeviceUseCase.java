package org.janus.modules.device.port.in;

import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * The devices that only their user has. A login with one of them needs no second factor, because the device is one.
 */
public interface ITrustDeviceUseCase {

    /**
     * @return whether this is one of them, before anybody logs in with it
     */
    boolean isTrusted(UUID userId, ClientInfo client);

    /**
     * @param withTwoFactors how the user logged in who asks for it. Who has a second factor has to show it first
     */
    Result<DeviceEntity> trust(UUID userId, UUID id, boolean withTwoFactors);

    Result<DeviceEntity> end(UUID userId, UUID id);

    void endAll(UUID userId);
}
