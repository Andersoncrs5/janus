package org.janus.modules.alert.application.service.notice;

import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.domain.message.Notification.NotificationBuilder;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SendNoticeUseCase")
class SendNoticeUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    Notifier notifier;
    @Spy
    TestClock clock = new TestClock();
    @Captor
    ArgumentCaptor<NotificationBuilder> news;
    @InjectMocks
    SendNoticeUseCase useCase;

    @ParameterizedTest
    @EnumSource(SecurityNotice.class)
    @DisplayName("tells the user what happened, when, and what to do if it was not them")
    void tells(SecurityNotice notice) {
        useCase.execute(USER, notice);

        verify(notifier).tell(eq(USER), news.capture());
        assertThat(news.getValue().build())
                .returns(notice.template(), Notification::template)
                .returns(notice.isUrgent(), Notification::urgent)
                .returns(notice.subject(), Notification::subject)
                .returns(List.of(notice.text(), "It happened on 1 January 2030 at 00:00 UTC."), Notification::text)
                .returns(List.of(notice.advice()), Notification::advice)
                .returns(Map.of("occurredAt", clock.now()), Notification::facts)
                .returns(null, Notification::action);
    }
}
