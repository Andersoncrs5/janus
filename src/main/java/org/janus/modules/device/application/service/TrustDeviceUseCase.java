package org.janus.modules.device.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.event.DeviceTrustEnded;
import org.janus.modules.device.domain.event.DeviceTrusted;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.modules.mfa.port.in.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.DeviceProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class TrustDeviceUseCase implements ITrustDeviceUseCase {

    private final DeviceRepository repository;
    private final IVerifySecondFactorUseCase secondFactor;
    private final DeviceProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    public boolean isTrusted(UUID userId, ClientInfo client) {
        return properties.trust().enabled() && Optional.ofNullable(client.device().tokenHash())
                .flatMap(token -> repository.findByToken(userId, token))
                .filter(device -> device.isTrusted(OffsetDateTime.now(clock)))
                .filter(device -> device.couldBe(client) && device.looksLike(client))
                .isPresent();
    }

    @Override
    @ResultTransaction
    public Result<DeviceEntity> trust(UUID userId, UUID id, boolean withTwoFactors) {
        if (!properties.trust().enabled()) {
            return Result.<DeviceEntity>forbidden("Every login needs the second factor here")
                    .withCode("device_trust_disabled");
        }
        if (!withTwoFactors && secondFactor.isEnabled(userId)) {
            return Result.<DeviceEntity>forbidden("Confirm who you are with the second factor first")
                    .withCode("mfa_required");
        }
        return findForUpdate(userId, id).flatMap(device -> {
            if (device.isRevoked()) {
                return Result.<DeviceEntity>conflict("You threw this device out. Log in with it again")
                        .withCode("device_revoked");
            }
            OffsetDateTime until = OffsetDateTime.now(clock).plus(properties.trust().lifetime());
            device.trust(until);
            events.fire(new DeviceTrusted(userId, id, until));
            return Result.ok(repository.save(device));
        });
    }

    @Override
    @ResultTransaction
    public Result<DeviceEntity> end(UUID userId, UUID id) {
        return findForUpdate(userId, id).flatMap(device -> {
            if (!device.isTrusted(OffsetDateTime.now(clock))) {
                return Result.ok(device);
            }
            device.setTrustedUntil(null);
            events.fire(new DeviceTrustEnded(userId, id));
            return Result.ok(repository.save(device));
        });
    }

    @Override
    @ResultTransaction
    public void endAll(UUID userId) {
        repository.endTrust(userId, OffsetDateTime.now(clock))
                .forEach(id -> events.fire(new DeviceTrustEnded(userId, id)));
    }

    private Result<DeviceEntity> findForUpdate(UUID userId, UUID id) {
        return repository.findOwnForUpdate(userId, id).map(Result::ok).orElseGet(TrustDeviceUseCase::unknown);
    }

    private static Result<DeviceEntity> unknown() {
        return Result.notFound("Device not found");
    }
}
