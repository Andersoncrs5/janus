package org.janus.modules.device.adapter.in.event;

import org.janus.modules.device.port.in.IManageDevicesUseCase;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.mfa.domain.event.SecondFactorEnabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("The devices of a user")
class DeviceUserEventsTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IManageDevicesUseCase devices;

    @Mock
    ITrustDeviceUseCase trust;

    @InjectMocks
    DeviceUserEvents events;

    @Test
    @DisplayName("go away with the user, and when the owner of the mailbox takes the account back")
    void forgotten() {
        events.forget(new UserDeleted(USER));
        events.forget(new AccountClaimed(USER));

        verify(devices, times(2)).forgetAll(USER);
        verifyNoInteractions(trust);
    }

    static Stream<Named<Consumer<DeviceUserEvents>>> doubts() {
        return Stream.of(
                Named.of("has another password", events -> events.distrust(new PasswordChanged(USER))),
                Named.of("has a second factor now", events -> events.distrust(new SecondFactorEnabled(USER))),
                Named.of("is deactivated", events -> events.distrust(new UserDeactivated(USER))));
    }

    @ParameterizedTest
    @MethodSource("doubts")
    @DisplayName("are not trusted anymore when the user ")
    void distrusted(Consumer<DeviceUserEvents> happening) {
        happening.accept(events);

        verify(trust).endAll(USER);
        verifyNoInteractions(devices);
    }
}
