package org.janus.modules.device.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.device.DeviceSamples;
import org.janus.modules.device.application.dto.RecognizedDevice;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.event.DeviceRegistered;
import org.janus.modules.device.domain.event.DeviceSuspected;
import org.janus.modules.device.domain.event.DeviceTrustEnded;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.modules.device.domain.recognition.DeviceState;
import org.janus.modules.device.domain.recognition.DeviceSuspicion;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.DeviceProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.device.DeviceSamples.CHROME;
import static org.janus.modules.device.DeviceSamples.FIREFOX;
import static org.janus.modules.device.DeviceSamples.NOW;
import static org.janus.modules.device.DeviceSamples.TOKEN;
import static org.janus.modules.device.DeviceSamples.client;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RecognizeDeviceUseCase")
class RecognizeDeviceUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID NEW_ID = UUID.randomUUID();
    private static final String HASH = SecretTokens.hash(TOKEN);

    @Mock
    DeviceRepository repository;

    @Spy
    DeviceProperties properties = ConfigMappings.of(DeviceProperties.class,
            Map.of("janus.security.device.max-per-user", "7"));

    @Mock
    Event<DomainEvent> events;

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    RecognizeDeviceUseCase useCase;

    @Captor
    ArgumentCaptor<DeviceEntity> stored;

    private final DeviceEntity known = DeviceSamples.device(USER);

    private void storesNew() {
        when(repository.insert(any())).thenAnswer(call -> {
            DeviceEntity device = call.getArgument(0);
            device.setId(NEW_ID);
            return device;
        });
    }

    private void knows(DeviceEntity device) {
        when(repository.findByTokenForUpdate(USER, HASH)).thenReturn(Optional.of(device));
    }

    @Nested
    @DisplayName("At a login")
    class Login {

        @Test
        @DisplayName("takes in a device without a token, gives it one, keeps only the hash, and forgets the oldest ones")
        void firstLogin() {
            storesNew();

            RecognizedDevice device = useCase.execute(USER, client(CHROME, null, "f1"));

            InOrder order = inOrder(repository, events);
            order.verify(repository).insert(stored.capture());
            order.verify(events).fire(new DeviceRegistered(USER, NEW_ID, DevicePlatform.WEB));
            order.verify(repository).deleteLeastSeen(USER, 7);
            assertThat(device).isEqualTo(new RecognizedDevice(NEW_ID, device.newToken(), DeviceState.NEW, false));
            assertThat(device.newToken()).hasSize(43);
            assertThat(device.toString()).doesNotContain(device.newToken());
            assertThat(stored.getValue())
                    .returns(USER, DeviceEntity::getUserId)
                    .returns("Chrome on Windows", DeviceEntity::getName)
                    .returns(DevicePlatform.WEB, DeviceEntity::getPlatform)
                    .returns(SecretTokens.hash(device.newToken()), DeviceEntity::getTokenHash)
                    .returns(SecretTokens.hash("f1"), DeviceEntity::getFingerprintHash)
                    .returns("203.0.113.9", DeviceEntity::getIpAddress)
                    .returns(CHROME, DeviceEntity::getUserAgent)
                    .returns(NOW, DeviceEntity::getLastSeenAt)
                    .returns(false, DeviceEntity::isSuspicious);
        }

        @Test
        @DisplayName("recognizes a device by its token, and gives it no other one")
        void knownDevice() {
            knows(known);
            known.trust(NOW.plusDays(1));

            assertThat(useCase.execute(USER, client(CHROME, TOKEN, null)))
                    .isEqualTo(new RecognizedDevice(known.getId(), null, DeviceState.KNOWN, true));

            verify(repository).save(known);
            verify(repository, never()).insert(any());
            assertThat(known.getLastSeenAt()).isEqualTo(NOW);
            verifyNoInteractions(events);
        }

        @Test
        @DisplayName("does not trust a device anymore whose fingerprint changed")
        void changedFingerprint() {
            knows(known);
            known.see(client(CHROME, TOKEN, "f1"), NOW);
            known.trust(NOW.plusDays(1));

            assertThat(useCase.execute(USER, client(CHROME, TOKEN, "f2")))
                    .isEqualTo(new RecognizedDevice(known.getId(), null, DeviceState.KNOWN, false));

            verify(events).fire(new DeviceTrustEnded(USER, known.getId()));
            verify(repository).save(stored.capture());
            assertThat(stored.getValue())
                    .returns(null, DeviceEntity::getTrustedUntil)
                    .returns(SecretTokens.hash("f2"), DeviceEntity::getFingerprintHash);
        }

        @Test
        @DisplayName("lets another user of the same browser have a device with the same token")
        void sharedBrowser() {
            storesNew();
            when(repository.existsByToken(HASH)).thenReturn(true);

            assertThat(useCase.execute(USER, client(CHROME, TOKEN, null)))
                    .isEqualTo(new RecognizedDevice(NEW_ID, null, DeviceState.NEW, false));

            verify(repository).insert(stored.capture());
            assertThat(stored.getValue().getTokenHash()).isEqualTo(HASH);
        }

        @Test
        @DisplayName("takes no token that the client made up")
        void madeUpToken() {
            storesNew();
            when(repository.existsByToken(HASH)).thenReturn(false);

            RecognizedDevice device = useCase.execute(USER, client(CHROME, TOKEN, null));

            verify(repository).insert(stored.capture());
            assertThat(device.newToken()).isNotNull().isNotEqualTo(TOKEN);
            assertThat(stored.getValue().getTokenHash()).isEqualTo(SecretTokens.hash(device.newToken()));
        }

        @Test
        @DisplayName("suspects both when another program has the token of a device")
        void copiedToken() {
            DeviceEntity copy = DeviceSamples.device(USER);
            storesNew();
            knows(known);
            known.trust(NOW.plusDays(1));
            when(repository.findByIdForUpdate(known.getId())).thenReturn(Optional.of(known));
            when(repository.findByIdForUpdate(NEW_ID)).thenReturn(Optional.of(copy));

            RecognizedDevice device = useCase.execute(USER, client(FIREFOX, TOKEN, null));

            assertThat(device).returns(DeviceState.COPIED, RecognizedDevice::state).returns(NEW_ID, RecognizedDevice::id);
            assertThat(device.newToken()).isNotNull();
            assertThat(List.of(known, copy)).allSatisfy(suspicious -> assertThat(suspicious)
                    .returns(NOW, DeviceEntity::getSuspiciousAt)
                    .returns(null, DeviceEntity::getTrustedUntil));
            assertThat(known.getUserAgent()).as("the device stays as it was").isEqualTo(CHROME);
            InOrder order = inOrder(events);
            order.verify(events).fire(new DeviceSuspected(USER, known.getId(), DeviceSuspicion.COPIED_TOKEN));
            order.verify(events).fire(new DeviceRegistered(USER, NEW_ID, DevicePlatform.WEB));
            order.verify(events).fire(new DeviceSuspected(USER, copy.getId(), DeviceSuspicion.COPIED_TOKEN));
        }

        @Test
        @DisplayName("takes a device that the user threw out for another one, and suspects it")
        void revokedDevice() {
            DeviceEntity back = DeviceSamples.device(USER);
            storesNew();
            known.revoke(NOW.minusDays(1));
            knows(known);
            when(repository.findByIdForUpdate(NEW_ID)).thenReturn(Optional.of(back));

            RecognizedDevice device = useCase.execute(USER, client(CHROME, TOKEN, null));

            assertThat(device).returns(DeviceState.REVOKED, RecognizedDevice::state).returns(false, RecognizedDevice::trusted);
            assertThat(device.newToken()).isNotNull();
            assertThat(back.isSuspicious()).isTrue();
            verify(events).fire(new DeviceSuspected(USER, back.getId(), DeviceSuspicion.REVOKED_TOKEN));
        }
    }

    @Nested
    @DisplayName("Later")
    class Later {

        @Test
        @DisplayName("records that the device is still in use")
        void sees() {
            useCase.see(NEW_ID, client(CHROME, null, null));

            verify(repository).recordUse(NEW_ID, "203.0.113.9", NOW);
        }

        @Test
        @DisplayName("has nothing to do for a session without a device")
        void noDevice() {
            useCase.see(null, client(CHROME, null, null));
            useCase.suspect(null, DeviceSuspicion.COPIED_SESSION);

            verifyNoInteractions(repository, events);
        }

        @Test
        @DisplayName("suspects a device, and nobody trusts it anymore")
        void suspects() {
            known.trust(NOW.plusDays(1));
            when(repository.findByIdForUpdate(known.getId())).thenReturn(Optional.of(known));

            useCase.suspect(known.getId(), DeviceSuspicion.COPIED_SESSION);

            InOrder order = inOrder(repository, events);
            order.verify(repository).save(known);
            order.verify(events).fire(new DeviceSuspected(USER, known.getId(), DeviceSuspicion.COPIED_SESSION));
            assertThat(known.isTrusted(NOW)).isFalse();
        }
    }
}
