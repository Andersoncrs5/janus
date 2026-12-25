package org.janus.modules.oauth.adapter.in.event;

import org.janus.modules.authentication.domain.event.SessionEnded;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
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

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Applications of a user who is")
class UserEventsTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IManageConnectedApplicationsUseCase applications;

    @InjectMocks
    UserEvents events;

    static Stream<Named<Consumer<UserEvents>>> happenings() {
        return Stream.of(
                Named.of("deactivated", events -> events.endAccess(new UserDeactivated(USER))),
                Named.of("deleted", events -> events.endAccess(new UserDeleted(USER))),
                Named.of("with another password", events -> events.endAccess(new PasswordChanged(USER))),
                Named.of("claimed by its owner", events -> events.endAccess(new AccountClaimed(USER))));
    }

    @ParameterizedTest
    @MethodSource("happenings")
    @DisplayName("lose what they got")
    void end(Consumer<UserEvents> happening) {
        happening.accept(events);

        verify(applications).endAll(USER);
    }

    @Test
    @DisplayName("hear that a session is over")
    void logOut() {
        UUID session = UUID.randomUUID();

        events.logOut(new SessionEnded(USER, session));

        verify(applications).logOut(session);
        verifyNoMoreInteractions(applications);
    }
}
