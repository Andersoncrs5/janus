package org.janus.modules.identity.adapter.out.mail;

import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;
import org.janus.shared.infrastructure.properties.LinkProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccountMailQueue")
class AccountMailQueueTest {

    @Mock
    IQueueEmailUseCase queueEmail;

    @Spy
    LinkProperties properties = ConfigMappings.of(LinkProperties.class, Map.of(
            "janus.links.reset-password-page", "https://app.janus.org/reset?lang=en",
            "janus.links.reset-password-lifetime", "PT1H",
            "janus.links.confirm-email-page", "https://app.janus.org/confirm"));

    @InjectMocks
    AccountMailQueue mail;

    @Captor
    ArgumentCaptor<EmailMessage> message;

    @Test
    @DisplayName("tells how to reset the password, while the link works")
    void resetPassword() {
        mail.resetPassword("ana@janus.org", "a-token");

        verify(queueEmail).execute(message.capture(), eq(Duration.ofHours(1)));
        assertThat(message.getValue())
                .returns("ana@janus.org", EmailMessage::recipient)
                .returns("Reset your password", EmailMessage::subject)
                .returns(new EmailMessage.Action("Choose another password",
                        "https://app.janus.org/reset?lang=en&token=a-token"), EmailMessage::action);
        assertThat(message.getValue().outro()).anySatisfy(text -> assertThat(text).contains("once", "for 1 hour"));
    }

    @Test
    @DisplayName("asks whether the address is theirs")
    void confirmEmail() {
        mail.confirmEmail("ana@janus.org", "a-token");

        verify(queueEmail).execute(message.capture(), eq(Duration.ofDays(1)));
        assertThat(message.getValue())
                .returns("ana@janus.org", EmailMessage::recipient)
                .returns("Confirm your e-mail", EmailMessage::subject)
                .returns(new EmailMessage.Action("Confirm e-mail", "https://app.janus.org/confirm?token=a-token"),
                        EmailMessage::action);
        assertThat(message.getValue().outro()).anySatisfy(text -> assertThat(text).contains("for 1 day"));
    }

    @Test
    @DisplayName("tells a new user where to choose the password")
    void invite() {
        mail.invite("ana@janus.org", "a-token");

        verify(queueEmail).execute(message.capture(), eq(Duration.ofDays(7)));
        assertThat(message.getValue())
                .returns("ana@janus.org", EmailMessage::recipient)
                .returns("Choose your password", EmailMessage::subject)
                .returns(new EmailMessage.Action("Choose a password",
                        "https://app.janus.org/reset?lang=en&token=a-token"), EmailMessage::action);
        assertThat(message.getValue().outro()).anySatisfy(text -> assertThat(text).contains("once", "for 7 days"));
    }

    @Test
    @DisplayName("asks whether the new address of an account is theirs")
    void confirmNewEmail() {
        mail.confirmNewEmail("new@janus.org", "a-token");

        verify(queueEmail).execute(message.capture(), eq(Duration.ofDays(1)));
        assertThat(message.getValue())
                .returns("new@janus.org", EmailMessage::recipient)
                .returns("Confirm your new e-mail", EmailMessage::subject)
                .returns(new EmailMessage.Action("Confirm e-mail", "https://app.janus.org/confirm?token=a-token"),
                        EmailMessage::action);
    }

    @Test
    @DisplayName("tells the old address that the account has another one, but not which one")
    void emailChanged() {
        mail.emailChanged("old@janus.org");

        verify(queueEmail).execute(message.capture(), eq(Duration.ofDays(1)));
        assertThat(message.getValue())
                .returns("old@janus.org", EmailMessage::recipient)
                .returns("The e-mail of your account changed", EmailMessage::subject)
                .returns(null, EmailMessage::action);
    }
}
