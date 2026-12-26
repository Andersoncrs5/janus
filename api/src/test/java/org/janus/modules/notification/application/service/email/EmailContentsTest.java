package org.janus.modules.notification.application.service.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.domain.email.QueuedEmail;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("EmailContents")
class EmailContentsTest {

    private static final UUID ID = UUID.randomUUID();
    private static final EmailMessage EMAIL = new EmailMessage(
            "ana@example.org", "Reset your password", List.of("Somebody asked."),
            new EmailMessage.Action("Choose a new password", "https://id.janus.org/reset?token=secret"), List.of("Bye."));

    @Mock
    SecretCipherPort cipher;

    @Spy
    JsonCodec json = new JsonCodec(new ObjectMapper());

    @InjectMocks
    EmailContents contents;

    @Captor
    ArgumentCaptor<String> text;

    @Test
    @DisplayName("encrypts all of the e-mail for that e-mail only, and reads it again")
    void sealsAndOpens() {
        when(cipher.encrypt(any(), eq("email:" + ID))).thenReturn("sealed");

        assertThat(contents.seal(ID, EMAIL)).isEqualTo("sealed");

        verify(cipher).encrypt(text.capture(), eq("email:" + ID));
        when(cipher.decrypt("sealed", "email:" + ID)).thenReturn(text.getValue());
        assertThat(contents.open(QueuedEmail.builder().id(ID).content("sealed").build()))
                .isEqualTo(EMAIL);
    }

    @Test
    @DisplayName("an e-mail does not show its links nor who it is for when it is written to a log")
    void secrecy() {
        assertThat(EMAIL).hasToString("EmailMessage[Reset your password]");
    }
}
