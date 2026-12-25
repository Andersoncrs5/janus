package org.janus.modules.alert.application.service.notice;

import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.domain.message.Notification.NotificationBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RemindOfExpiringKeyUseCase")
class RemindOfExpiringKeyUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    Notifier notifier;
    @Captor
    ArgumentCaptor<NotificationBuilder> news;
    @InjectMocks
    RemindOfExpiringKeyUseCase useCase;

    @Test
    @DisplayName("says which key it is, until when it works and what to do, and is of no use after that")
    void reminds() {
        OffsetDateTime expiresAt = OffsetDateTime.parse("2030-01-08T07:30:00-03:00");

        UUID key = UUID.randomUUID();

        useCase.execute(new ApiKeyExpiring(USER, key, "janus_Ab12", expiresAt));

        verify(notifier).tell(eq(USER), news.capture());
        assertThat(news.getValue().build())
                .returns("api-key-expiring", Notification::template)
                .returns(false, Notification::urgent)
                .returns("One of your API keys stops working soon", Notification::subject)
                .returns(List.of("The API key that starts with janus_Ab12 works until 8 January 2030 at 10:30 UTC."),
                        Notification::text)
                .returns(List.of("Create another one, put it in the program that uses this one, and then revoke this "
                        + "one."), Notification::advice)
                .returns(Map.of("keyId", key, "start", "janus_Ab12", "worksUntil", expiresAt), Notification::facts);
    }
}
