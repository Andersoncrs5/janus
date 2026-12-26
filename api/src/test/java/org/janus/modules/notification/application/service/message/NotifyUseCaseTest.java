package org.janus.modules.notification.application.service.message;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.janus.modules.notification.application.service.email.EmailQueue;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.domain.message.Notification.Action;
import org.janus.modules.reliability.domain.outbox.OutgoingMessage;
import org.janus.modules.reliability.port.in.outbox.IQueueMessageUseCase;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.properties.NotifyProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("NotifyUseCase")
class NotifyUseCaseTest {

    private static final UUID ANA = UUID.fromString("5b0c2a34-6f51-4d1c-8f0e-0d4a0f7b7d11");
    private static final Notification PASSWORD_CHANGED = Notification.builder()
            .template("password-changed")
            .userId(ANA)
            .email("ana@janus.org")
            .urgent(true)
            .subject("Your password changed")
            .text(List.of("Your account has another password."))
            .advice(List.of("If it was not you, tell us."))
            .facts(Map.of("times", 1))
            .usefulFor(Duration.ofDays(1))
            .build();
    private static final Notification RESET_PASSWORD = Notification.builder()
            .template("reset-password")
            .userId(ANA)
            .email("ana@janus.org")
            .subject("Reset your password")
            .text(List.of("Go on here:"))
            .action(new Action("Choose another password", "https://id.janus.org/reset?token=abc", true))
            .advice(List.of("The link works once."))
            .usefulFor(Duration.ofHours(1))
            .build();

    @Mock
    IQueueMessageUseCase queueMessage;

    @Mock
    EmailQueue emails;

    @Captor
    ArgumentCaptor<OutgoingMessage> messages;

    private NotifyUseCase useCase(boolean enabled, String... turnedOff) {
        Map<String, String> settings = new HashMap<>(Map.of("janus.notify.enabled", String.valueOf(enabled)));
        for (String channel : List.of("email", "email-link", "sms", "push", "in-app")) {
            settings.put("janus.notify.channels." + channel + ".enabled",
                    String.valueOf(!List.of(turnedOff).contains(channel)));
            settings.put("janus.notify.channels." + channel + ".name", "janus." + channel + ".notify");
        }
        return new NotifyUseCase(
                ConfigMappings.of(NotifyProperties.class, settings), queueMessage, emails, new TestClock());
    }

    private static String contentOf(OutgoingMessage message) {
        return new JsonCodec(new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)).write(message.content());
    }

    @Test
    @DisplayName("leaves a message in the topic of each channel, about the user")
    void everyChannel() {
        useCase(true).execute(PASSWORD_CHANGED);

        verify(queueMessage, times(4)).execute(messages.capture());
        assertThat(messages.getAllValues())
                .extracting(OutgoingMessage::topic)
                .containsExactly("janus.email.notify", "janus.sms.notify", "janus.push.notify", "janus.in-app.notify");
        assertThat(messages.getAllValues())
                .extracting(OutgoingMessage::type)
                .containsExactly(
                        "notification.email", "notification.sms", "notification.push", "notification.in-app");
        assertThat(messages.getAllValues()).extracting(OutgoingMessage::subject).containsOnly(ANA.toString());
        verifyNoInteractions(emails);
    }

    @Test
    @DisplayName("says what happened and until when it matters, and tells the address only to who sends e-mails")
    void content() {
        useCase(true).execute(PASSWORD_CHANGED);

        verify(queueMessage, times(4)).execute(messages.capture());
        String rest = """
                "urgent":true,"expiresAt":"2030-01-02T00:00:00Z","content":{"subject":"Your password changed",\
                "text":["Your account has another password."],"advice":["If it was not you, tell us."]},\
                "facts":{"times":1}}""";
        assertThat(contentOf(messages.getAllValues().getFirst())).isEqualTo("{\"template\":\"password-changed\","
                + "\"recipient\":{\"userId\":\"" + ANA + "\",\"email\":\"ana@janus.org\"}," + rest);
        assertThat(messages.getAllValues().subList(1, 4)).allSatisfy(message ->
                assertThat(contentOf(message)).isEqualTo("{\"template\":\"password-changed\","
                        + "\"recipient\":{\"userId\":\"" + ANA + "\"}," + rest));
    }

    @Test
    @DisplayName("keeps the links that let somebody in for a topic of their own")
    void links() {
        useCase(true).execute(RESET_PASSWORD);

        verify(queueMessage).execute(messages.capture());
        assertThat(messages.getValue())
                .returns("janus.email-link.notify", OutgoingMessage::topic)
                .returns("notification.email-link", OutgoingMessage::type);
        assertThat(contentOf(messages.getValue())).contains(
                "\"action\":{\"label\":\"Choose another password\",\"link\":\"https://id.janus.org/reset?token=abc\"}");
        verifyNoInteractions(emails);
    }

    @Test
    @DisplayName("sends the e-mails from here while there is no other system")
    void alone() {
        useCase(false).execute(PASSWORD_CHANGED);
        useCase(false).execute(RESET_PASSWORD);

        verify(emails).add(PASSWORD_CHANGED);
        verify(emails).add(RESET_PASSWORD);
        verifyNoInteractions(queueMessage);
    }

    @Test
    @DisplayName("sends from here the e-mails that the other system does not want, and nothing by another channel")
    void turnedOff() {
        NotifyUseCase useCase = useCase(true, "email-link", "sms", "push");

        useCase.execute(RESET_PASSWORD);
        useCase.execute(PASSWORD_CHANGED);

        verify(emails).add(RESET_PASSWORD);
        verifyNoMoreInteractions(emails);
        verify(queueMessage, times(2)).execute(messages.capture());
        assertThat(messages.getAllValues()).extracting(OutgoingMessage::topic)
                .containsExactly("janus.email.notify", "janus.in-app.notify");
    }
}
