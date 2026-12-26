package org.janus.modules.identity.adapter.out.mail;

import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.port.in.message.INotifyUseCase;
import org.janus.shared.infrastructure.properties.LinkProperties;
import org.janus.support.ConfigMappings;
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

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AccountMailQueue")
class AccountMailQueueTest {

    private static final UUID ANA = UUID.randomUUID();

    @Mock
    INotifyUseCase notifyUser;

    @Spy
    LinkProperties properties = ConfigMappings.of(LinkProperties.class, Map.of(
            "janus.links.reset-password-page", "https://app.janus.org/reset?lang=en",
            "janus.links.reset-password-lifetime", "PT1H",
            "janus.links.confirm-email-page", "https://app.janus.org/confirm"));

    @InjectMocks
    AccountMailQueue mail;

    @Captor
    ArgumentCaptor<Notification> message;

    @Test
    @DisplayName("tells how to reset the password, while the link works")
    void resetPassword() {
        mail.resetPassword(ANA, "ana@janus.org", "a-token");

        verify(notifyUser).execute(message.capture());
        assertThat(message.getValue())
                .returns(ANA, Notification::userId)
                .returns(Duration.ofHours(1), Notification::usefulFor)
                .returns("ana@janus.org", Notification::email)
                .returns("reset-password", Notification::template)
                .returns("Reset your password", Notification::subject)
                .returns(new Notification.Action("Choose another password",
                        "https://app.janus.org/reset?lang=en&token=a-token", true), Notification::action);
        assertThat(message.getValue().advice()).anySatisfy(text -> assertThat(text).contains("once", "for 1 hour"));
    }

    @Test
    @DisplayName("asks whether the address is theirs")
    void confirmEmail() {
        mail.confirmEmail(ANA, "ana@janus.org", "a-token");

        verify(notifyUser).execute(message.capture());
        assertThat(message.getValue())
                .returns(ANA, Notification::userId)
                .returns(Duration.ofDays(1), Notification::usefulFor)
                .returns("ana@janus.org", Notification::email)
                .returns("confirm-email", Notification::template)
                .returns("Confirm your e-mail", Notification::subject)
                .returns(new Notification.Action("Confirm e-mail", "https://app.janus.org/confirm?token=a-token", true),
                        Notification::action);
        assertThat(message.getValue().advice()).anySatisfy(text -> assertThat(text).contains("for 1 day"));
    }

    @Test
    @DisplayName("tells a new user where to choose the password")
    void invite() {
        mail.invite(ANA, "ana@janus.org", "a-token");

        verify(notifyUser).execute(message.capture());
        assertThat(message.getValue())
                .returns(ANA, Notification::userId)
                .returns(Duration.ofDays(7), Notification::usefulFor)
                .returns("ana@janus.org", Notification::email)
                .returns("invitation", Notification::template)
                .returns("Choose your password", Notification::subject)
                .returns(new Notification.Action("Choose a password",
                        "https://app.janus.org/reset?lang=en&token=a-token", true), Notification::action);
        assertThat(message.getValue().advice()).anySatisfy(text -> assertThat(text).contains("once", "for 7 days"));
    }

    @Test
    @DisplayName("asks whether the new address of an account is theirs")
    void confirmNewEmail() {
        mail.confirmNewEmail(ANA, "new@janus.org", "a-token");

        verify(notifyUser).execute(message.capture());
        assertThat(message.getValue())
                .returns(ANA, Notification::userId)
                .returns(Duration.ofDays(1), Notification::usefulFor)
                .returns("new@janus.org", Notification::email)
                .returns("confirm-new-email", Notification::template)
                .returns("Confirm your new e-mail", Notification::subject)
                .returns(new Notification.Action("Confirm e-mail", "https://app.janus.org/confirm?token=a-token", true),
                        Notification::action);
    }

    @Test
    @DisplayName("tells the old address that the account has another one, but not which one")
    void emailChanged() {
        mail.emailChanged(ANA, "old@janus.org");

        verify(notifyUser).execute(message.capture());
        assertThat(message.getValue())
                .returns(ANA, Notification::userId)
                .returns(Duration.ofDays(1), Notification::usefulFor)
                .returns("old@janus.org", Notification::email)
                .returns("email-changed", Notification::template)
                .returns("The e-mail of your account changed", Notification::subject)
                .returns(true, Notification::urgent)
                .returns(null, Notification::action);
    }
}
