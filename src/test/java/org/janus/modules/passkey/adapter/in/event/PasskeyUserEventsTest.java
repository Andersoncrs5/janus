package org.janus.modules.passkey.adapter.in.event;

import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Passkeys")
class PasskeyUserEventsTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IManagePasskeysUseCase passkeys;

    @InjectMocks
    PasskeyUserEvents events;

    @Test
    @DisplayName("go away with the user, and when the account gets its rightful owner")
    void forgets() {
        events.forget(new UserDeleted(USER));
        events.forget(new AccountClaimed(USER));

        verify(passkeys, times(2)).removeAll(USER);
    }
}
