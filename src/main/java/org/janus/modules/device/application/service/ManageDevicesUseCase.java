package org.janus.modules.device.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.device.application.dto.DeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.event.DeviceForgotten;
import org.janus.modules.device.domain.event.DeviceRevoked;
import org.janus.modules.device.port.in.IManageDevicesUseCase;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageDevicesUseCase implements IManageDevicesUseCase {

    private final DeviceRepository repository;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    public Page<DeviceEntity> find(UUID userId, DeviceFilterDTO filter) {
        return repository.findAll(userId, filter);
    }

    @Override
    public Result<DeviceEntity> find(UUID userId, UUID id) {
        return repository.findOwn(userId, id).map(Result::ok).orElseGet(ManageDevicesUseCase::unknown);
    }

    @Override
    @ResultTransaction
    public Result<DeviceEntity> rename(UUID userId, UUID id, String name) {
        return findForUpdate(userId, id).flatMap(device -> {
            device.setName(name.strip());
            return Result.ok(repository.save(device));
        });
    }

    @Override
    @ResultTransaction
    public Result<DeviceEntity> revoke(UUID userId, UUID id) {
        return findForUpdate(userId, id).flatMap(device -> {
            if (device.isRevoked()) {
                return Result.ok(device);
            }
            device.revoke(OffsetDateTime.now(clock));
            events.fire(new DeviceRevoked(userId, id));
            return Result.ok(repository.save(device));
        });
    }

    @Override
    @ResultTransaction
    public Result<Void> forget(UUID userId, UUID id) {
        return findForUpdate(userId, id).flatMap(device -> {
            // Before the row goes away: its sessions would not know anymore that they are of this device
            events.fire(new DeviceForgotten(userId, id));
            repository.deleteForceById(id);
            return Result.ok();
        });
    }

    @Override
    @ResultTransaction
    public void forgetAll(UUID userId) {
        repository.deleteByUserId(userId);
    }

    private Result<DeviceEntity> findForUpdate(UUID userId, UUID id) {
        return repository.findOwnForUpdate(userId, id).map(Result::ok).orElseGet(ManageDevicesUseCase::unknown);
    }

    private static Result<DeviceEntity> unknown() {
        return Result.notFound("Device not found");
    }
}
