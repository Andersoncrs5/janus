package org.janus.modules.authentication.adapter.in.event;

import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.device.domain.event.DeviceForgotten;
import org.janus.modules.device.domain.event.DeviceRevoked;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("What the sessions do when something happens to a user")
class IdentityEventsTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID DEVICE = UUID.randomUUID();

    @Mock
    IManageSessionsUseCase sessions;

    @InjectMocks
    IdentityEvents events;

    static Stream<Named<Consumer<IdentityEvents>>> happenings() {
        return Stream.of(
                Named.of("deactivated", events -> events.endSessions(new UserDeactivated(USER))),
                Named.of("deleted", events -> events.endSessions(new UserDeleted(USER))),
                Named.of("with another password", events -> events.endSessions(new PasswordChanged(USER))),
                Named.of("claimed by its owner", events -> events.endSessions(new AccountClaimed(USER))));
    }

    @ParameterizedTest
    @MethodSource("happenings")
    @DisplayName("they end")
    void end(Consumer<IdentityEvents> happening) {
        happening.accept(events);

        verify(sessions).endAll(USER);
    }

    static Stream<Named<Consumer<IdentityEvents>>> deviceEvents() {
        return Stream.of(
                Named.of("thrown out", events -> events.endSessions(new DeviceRevoked(USER, DEVICE))),
                Named.of("forgotten", events -> events.endSessions(new DeviceForgotten(USER, DEVICE))));
    }

    @ParameterizedTest
    @MethodSource("deviceEvents")
    @DisplayName("only the ones of a device end when it is ")
    void endOnDevice(Consumer<IdentityEvents> happening) {
        happening.accept(events);

        verify(sessions).endOnDevice(USER, DEVICE);
        verifyNoMoreInteractions(sessions);
    }
}
