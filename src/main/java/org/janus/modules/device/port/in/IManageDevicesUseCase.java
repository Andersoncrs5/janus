package org.janus.modules.device.port.in;

import org.janus.modules.device.application.dto.DeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * What users may do with their own devices.
 */
public interface IManageDevicesUseCase {

    Page<DeviceEntity> find(UUID userId, DeviceFilterDTO filter);

    Result<DeviceEntity> find(UUID userId, UUID id);

    Result<DeviceEntity> rename(UUID userId, UUID id, String name);

    /**
     * Throws the device out: its sessions end, and it stays in the history.
     */
    Result<DeviceEntity> revoke(UUID userId, UUID id);

    /**
     * Deletes the device for good, and ends its sessions.
     */
    Result<Void> forget(UUID userId, UUID id);

    void forgetAll(UUID userId);
}
