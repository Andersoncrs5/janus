package org.janus.modules.notification.adapter.out.mail;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponse.Status;
import org.janus.modules.notification.port.out.EmailSender;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@Tag("unit")
@DisplayName("The health of the mail server")
@ExtendWith(MockitoExtension.class)
class MailHealthTest {

    @Mock
    EmailSender sender;

    @ParameterizedTest
    @CsvSource({
            "false, UP,   Gets the e-mails",
            "true,  DOWN, Does not work. The e-mails wait in the database",
    })
    @DisplayName("is what the last e-mails showed: it has a pause: {0}, so it is {1}")
    void states(boolean isPaused, Status status, String state) {
        when(sender.isPaused()).thenReturn(isPaused);

        assertThat(new MailHealth(sender).call())
                .returns("Mail server", HealthCheckResponse::getName)
                .returns(status, HealthCheckResponse::getStatus)
                .returns(Optional.of(Map.of("state", state)), HealthCheckResponse::getData);
    }
}
