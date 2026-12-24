package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.shared.domain.client.ClientInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("LoginJournal")
class LoginJournalTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UUID USER = UUID.randomUUID();

    @Mock
    LoginAttemptRepository attempts;

    @InjectMocks
    LoginJournal journal;

    @Captor
    ArgumentCaptor<LoginAttemptEntity> attempt;

    private void assertRecorded(UUID userId, boolean success, String reason) {
        verify(attempts).insert(attempt.capture());
        assertThat(attempt.getValue())
                .returns(userId, LoginAttemptEntity::getUserId)
                .returns("user@janus.org", LoginAttemptEntity::getEmailAttempted)
                .returns("10.0.0.7", LoginAttemptEntity::getIpAddress)
                .returns("JUnit", LoginAttemptEntity::getUserAgent)
                .returns(success, LoginAttemptEntity::getSuccess)
                .returns(reason, LoginAttemptEntity::getFailureReason);
    }

    @Test
    @DisplayName("records who logged in, and from where")
    void succeeded() {
        journal.succeeded("user@janus.org", USER, CLIENT);

        assertRecorded(USER, true, null);
    }

    @Test
    @DisplayName("records why somebody did not get in, even if nobody has the e-mail")
    void failed() {
        journal.failed("user@janus.org", null, CLIENT, "invalid_credentials");

        assertRecorded(null, false, "invalid_credentials");
    }
}
