package org.janus.modules.device.port.in;

import org.janus.modules.device.application.dto.UserDeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * What operators may do with the devices of others.
 */
public interface IAdministerDevicesUseCase {

    Page<DeviceEntity> find(UserDeviceFilterDTO filter);

    Result<DeviceEntity> revoke(UUID userId, UUID id, Caller operator);
}
