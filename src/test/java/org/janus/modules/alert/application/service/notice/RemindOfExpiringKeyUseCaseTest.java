package org.janus.modules.alert.application.service.notice;

import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("RemindOfExpiringKeyUseCase")
class RemindOfExpiringKeyUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    ConfirmedMailboxes mailboxes;
    @InjectMocks
    RemindOfExpiringKeyUseCase useCase;

    @Test
    @DisplayName("says which key it is, until when it works and what to do, and is of no use after that")
    void reminds() {
        OffsetDateTime expiresAt = OffsetDateTime.parse("2030-01-08T07:30:00-03:00");

        useCase.execute(new ApiKeyExpiring(USER, UUID.randomUUID(), "janus_Ab12", expiresAt));

        verify(mailboxes).write(USER, "One of your API keys stops working soon",
                List.of("The API key that starts with janus_Ab12 works until 8 January 2030 at 10:30 UTC."),
                "Create another one, put it in the program that uses this one, and then revoke this one.");
    }
}
