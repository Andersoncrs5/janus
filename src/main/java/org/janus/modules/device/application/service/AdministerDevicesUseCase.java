package org.janus.modules.device.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.device.application.dto.UserDeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.port.in.IAdministerDevicesUseCase;
import org.janus.modules.device.port.in.IManageDevicesUseCase;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerDevicesUseCase implements IAdministerDevicesUseCase {

    private final DeviceRepository repository;
    private final OperatorLimits limits;
    private final IManageDevicesUseCase devices;

    @Override
    public Page<DeviceEntity> find(UserDeviceFilterDTO filter) {
        return repository.findAll(filter);
    }

    @Override
    @ResultTransaction
    public Result<DeviceEntity> revoke(UUID userId, UUID id, Caller operator) {
        return limits.checkUser(userId, operator).flatMap(allowed -> devices.revoke(userId, id));
    }
}
