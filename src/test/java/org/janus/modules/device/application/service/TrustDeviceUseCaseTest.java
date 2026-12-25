package org.janus.modules.device.application.service;

import jakarta.enterprise.event.Event;
import org.janus.modules.device.DeviceSamples;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.event.DeviceTrustEnded;
import org.janus.modules.device.domain.event.DeviceTrusted;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.modules.mfa.port.in.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.DeviceProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.device.DeviceSamples.CHROME;
import static org.janus.modules.device.DeviceSamples.FIREFOX;
import static org.janus.modules.device.DeviceSamples.NOW;
import static org.janus.modules.device.DeviceSamples.TOKEN;
import static org.janus.modules.device.DeviceSamples.client;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("TrustDeviceUseCase")
class TrustDeviceUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final String HASH = SecretTokens.hash(TOKEN);

    @Mock
    DeviceRepository repository;

    @Mock
    IVerifySecondFactorUseCase secondFactor;

    @Mock
    Event<DomainEvent> events;

    private final DeviceEntity device = DeviceSamples.device(USER);

    private TrustDeviceUseCase useCase(boolean enabled) {
        DeviceProperties properties = ConfigMappings.of(DeviceProperties.class,
                Map.of("janus.security.device.trust.enabled", String.valueOf(enabled)));
        return new TrustDeviceUseCase(repository, secondFactor, properties, events, new TestClock());
    }

    private void stored() {
        when(repository.findOwnForUpdate(USER, device.getId())).thenReturn(Optional.of(device));
    }

    @Nested
    @DisplayName("Before a login")
    class BeforeLogin {

        @BeforeEach
        void setUp() {
            lenient().when(repository.findByToken(USER, HASH)).thenReturn(Optional.of(device));
            device.see(client(CHROME, TOKEN, "f1"), NOW);
            device.trust(NOW.plusDays(1));
        }

        @Test
        @DisplayName("knows a device that the user trusts")
        void trusted() {
            assertThat(useCase(true).isTrusted(USER, client(CHROME, TOKEN, "f1"))).isTrue();
        }

        static Stream<Arguments> others() {
            return Stream.of(
                    argumentSet("nothing that says which device it is", client(CHROME, null, "f1")),
                    argumentSet("another token", client(CHROME, "another", "f1")),
                    argumentSet("another program", client(FIREFOX, TOKEN, "f1")),
                    argumentSet("another fingerprint", client(CHROME, TOKEN, "f2")),
                    argumentSet("no fingerprint anymore", client(CHROME, TOKEN, null)));
        }

        @ParameterizedTest
        @MethodSource("others")
        @DisplayName("trusts no client with ")
        void notTrusted(ClientInfo client) {
            assertThat(useCase(true).isTrusted(USER, client)).isFalse();
        }

        @Test
        @DisplayName("trusts nothing when the time is over, or where nobody may trust a device")
        void over() {
            assertThat(useCase(false).isTrusted(USER, client(CHROME, TOKEN, "f1"))).isFalse();

            device.trust(NOW);
            assertThat(useCase(true).isTrusted(USER, client(CHROME, TOKEN, "f1"))).isFalse();
        }
    }

    @Nested
    @DisplayName("When the user trusts a device")
    class Trust {

        @Test
        @DisplayName("keeps it for thirty days, and tells the others")
        void trusts() {
            stored();
            when(repository.save(device)).thenReturn(device);

            Result<DeviceEntity> result = useCase(true).trust(USER, device.getId(), true);

            assertThat(result.getData().getTrustedUntil()).isEqualTo(NOW.plusDays(30));
            verify(events).fire(new DeviceTrusted(USER, device.getId(), NOW.plusDays(30)));
            verifyNoInteractions(secondFactor);
        }

        @Test
        @DisplayName("does not ask for a second factor that the user does not have")
        void withoutSecondFactor() {
            stored();
            when(repository.save(device)).thenReturn(device);

            assertThat(useCase(true).trust(USER, device.getId(), false).isSuccess()).isTrue();
            verify(secondFactor).isEnabled(USER);
        }

        @Test
        @DisplayName("asks who has a second factor to show it first")
        void needsSecondFactor() {
            when(secondFactor.isEnabled(USER)).thenReturn(true);

            assertThat(useCase(true).trust(USER, device.getId(), false))
                    .returns(403, Result::getStatus)
                    .returns("mfa_required", Result::getCode);
            verifyNoInteractions(repository, events);
        }

        @Test
        @DisplayName("refuses where nobody may trust a device")
        void disabled() {
            assertThat(useCase(false).trust(USER, device.getId(), true))
                    .returns(403, Result::getStatus)
                    .returns("device_trust_disabled", Result::getCode);
            verifyNoInteractions(repository, events);
        }

        @Test
        @DisplayName("refuses a device that was thrown out")
        void revoked() {
            device.revoke(NOW);
            stored();

            assertThat(useCase(true).trust(USER, device.getId(), true))
                    .returns(409, Result::getStatus)
                    .returns("device_revoked", Result::getCode);
            verify(repository, never()).save(any());
            verifyNoInteractions(events);
        }

        @Test
        @DisplayName("does not know the device of somebody else")
        void ofAnother() {
            assertThat(useCase(true).trust(UUID.randomUUID(), device.getId(), true))
                    .returns(404, Result::getStatus);
            verify(repository, never()).save(any());
            verifyNoInteractions(events);
        }
    }

    @Nested
    @DisplayName("When the trust ends")
    class End {

        @Test
        @DisplayName("tells the others, but only when there was any")
        void ends() {
            stored();
            device.trust(NOW.plusDays(1));
            when(repository.save(device)).thenReturn(device);

            assertThat(useCase(true).end(USER, device.getId()).getData().getTrustedUntil()).isNull();
            assertThat(useCase(true).end(USER, device.getId()).isSuccess()).isTrue();

            verify(repository, times(1)).save(device);
            verify(events, times(1)).fire(new DeviceTrustEnded(USER, device.getId()));
        }

        @Test
        @DisplayName("can end for all the devices of the user at once")
        void endsAll() {
            UUID other = UUID.randomUUID();
            when(repository.endTrust(USER, NOW)).thenReturn(List.of(device.getId(), other));

            useCase(true).endAll(USER);

            InOrder order = inOrder(events);
            order.verify(events).fire(new DeviceTrustEnded(USER, device.getId()));
            order.verify(events).fire(new DeviceTrustEnded(USER, other));
        }
    }
}
