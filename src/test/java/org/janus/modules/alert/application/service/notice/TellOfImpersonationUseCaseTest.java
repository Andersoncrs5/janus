package org.janus.modules.alert.application.service.notice;

import org.janus.modules.authentication.domain.event.UserImpersonated;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.domain.message.Notification.NotificationBuilder;
import org.janus.shared.infrastructure.properties.ImpersonationProperties;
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

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("TellOfImpersonationUseCase")
class TellOfImpersonationUseCaseTest {

    private static final UserImpersonated EVENT =
            new UserImpersonated(UUID.randomUUID(), UUID.randomUUID(), "Ticket 4512.");

    private final TestClock clock = new TestClock();

    @Mock
    Notifier notifier;

    @Captor
    ArgumentCaptor<NotificationBuilder> news;

    private TellOfImpersonationUseCase useCase(boolean tellUser) {
        return new TellOfImpersonationUseCase(notifier, ConfigMappings.of(ImpersonationProperties.class,
                Map.of("janus.security.impersonation.tell-user", String.valueOf(tellUser))), clock);
    }

    @Test
    @DisplayName("tells the user at once that somebody is in the account, when and why")
    void tells() {
        useCase(true).execute(EVENT);

        verify(notifier).tell(eq(EVENT.userId()), news.capture());
        Notification told = news.getValue().build();
        assertThat(told)
                .returns("impersonated", Notification::template)
                .returns(true, Notification::urgent)
                .returns(Map.of("occurredAt", clock.now(), "reason", "Ticket 4512."), Notification::facts);
        assertThat(told.text())
                .contains("The reason is: Ticket 4512.")
                .last().asString().startsWith("It started on 1 January 2030 at 00:00 UTC.");
    }

    @Test
    @DisplayName("tells nothing when the settings say so")
    void quiet() {
        useCase(false).execute(EVENT);

        verifyNoInteractions(notifier);
    }
}
