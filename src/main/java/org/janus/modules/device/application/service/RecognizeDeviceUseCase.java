package org.janus.modules.device.application.service;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.device.application.dto.RecognizedDevice;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.event.DeviceRegistered;
import org.janus.modules.device.domain.event.DeviceSuspected;
import org.janus.modules.device.domain.event.DeviceTrustEnded;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.modules.device.domain.recognition.DeviceState;
import org.janus.modules.device.domain.recognition.DeviceSuspicion;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Program;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.DeviceProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RecognizeDeviceUseCase implements IRecognizeDeviceUseCase {

    private final DeviceRepository repository;
    private final DeviceProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    /**
     * It never refuses a device. Who throws the token away is a new one, so a refusal would only stop honest people.
     */
    @Override
    @ResultTransaction
    public RecognizedDevice execute(UUID userId, ClientInfo client) {
        DeviceEntity device = Optional.ofNullable(client.device().tokenHash())
                .flatMap(token -> repository.findByTokenForUpdate(userId, token))
                .orElse(null);
        if (device == null) {
            return register(userId, client, tokenOfAnother(client), DeviceState.NEW);
        }
        if (device.isRevoked()) {
            return suspectNew(register(userId, client, null, DeviceState.REVOKED), DeviceSuspicion.REVOKED_TOKEN);
        }
        if (!device.couldBe(client)) {
            suspect(device.getId(), DeviceSuspicion.COPIED_TOKEN);
            return suspectNew(register(userId, client, null, DeviceState.COPIED), DeviceSuspicion.COPIED_TOKEN);
        }
        return welcome(device, client);
    }

    private RecognizedDevice welcome(DeviceEntity device, ClientInfo client) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (device.isTrusted(now) && !device.looksLike(client)) {
            device.setTrustedUntil(null);
            events.fire(new DeviceTrustEnded(device.getUserId(), device.getId()));
        }
        device.see(client, now);
        repository.save(device);
        return new RecognizedDevice(device.getId(), null, DeviceState.KNOWN, device.isTrusted(now));
    }

    /**
     * @return the hash of the token that the client has, when Janus gave it to another user of the same browser
     */
    @Nullable
    private String tokenOfAnother(ClientInfo client) {
        return Optional.ofNullable(client.device().tokenHash()).filter(repository::existsByToken).orElse(null);
    }

    private RecognizedDevice register(
            UUID userId, ClientInfo client, @Nullable String tokenHash, DeviceState state) {
        String newToken = tokenHash == null ? SecretTokens.generate() : null;
        DeviceEntity device = DeviceEntity.builder()
                .userId(userId)
                .name(Program.of(client.userAgent()).description())
                .platform(DevicePlatform.of(client.userAgent()))
                .tokenHash(newToken == null ? tokenHash : SecretTokens.hash(newToken))
                .build();
        device.see(client, OffsetDateTime.now(clock));
        UUID id = repository.insert(device).getId();
        events.fire(new DeviceRegistered(userId, id, device.getPlatform()));
        repository.deleteLeastSeen(userId, properties.maxPerUser());
        return new RecognizedDevice(id, newToken, state, false);
    }

    private RecognizedDevice suspectNew(RecognizedDevice device, DeviceSuspicion reason) {
        suspect(device.id(), reason);
        return device;
    }

    @Override
    @ResultTransaction
    public void see(@Nullable UUID id, ClientInfo client) {
        if (id != null) {
            repository.recordUse(id, client.ipAddress(), OffsetDateTime.now(clock));
        }
    }

    @Override
    @ResultTransaction
    public void suspect(@Nullable UUID id, DeviceSuspicion reason) {
        Optional.ofNullable(id).flatMap(repository::findByIdForUpdate).ifPresent(device -> {
            device.suspect(OffsetDateTime.now(clock));
            repository.save(device);
            events.fire(new DeviceSuspected(device.getUserId(), device.getId(), reason));
        });
    }
}
