package org.janus.modules.alert.application.service.notice;

import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SendNoticeUseCase")
class SendNoticeUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IFindUserByIdUseCase findUser;

    @Mock
    IQueueEmailUseCase queueEmail;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    SendNoticeUseCase useCase;

    @Captor
    ArgumentCaptor<EmailMessage> email;

    private static UserEntity user(boolean verified) {
        return UserEntity.builder().id(USER).email("ana@janus.org").isEmailVerified(verified).build();
    }

    @ParameterizedTest
    @EnumSource(SecurityNotice.class)
    @DisplayName("tells the user what happened, when, and what to do if it was not them")
    void tells(SecurityNotice notice) {
        when(findUser.execute(USER)).thenReturn(Result.ok(user(true)));

        useCase.execute(USER, notice);

        verify(queueEmail).execute(email.capture(), eq(Duration.ofDays(1)));
        assertThat(email.getValue())
                .returns("ana@janus.org", EmailMessage::recipient)
                .returns(notice.subject(), EmailMessage::subject)
                .returns(List.of(notice.text(), "It happened on 1 January 2030 at 00:00 UTC."), EmailMessage::intro)
                .returns(null, EmailMessage::action)
                .returns(List.of(notice.advice()), EmailMessage::outro);
    }

    @Test
    @DisplayName("writes nothing to an address that the user did not confirm, because it may belong to somebody else")
    void notConfirmed() {
        when(findUser.execute(USER)).thenReturn(Result.ok(user(false)));

        useCase.execute(USER, SecurityNotice.PASSWORD_CHANGED);

        verifyNoInteractions(queueEmail);
    }

    @Test
    @DisplayName("has nobody to write to once the user is gone")
    void gone() {
        when(findUser.execute(USER)).thenReturn(Result.notFound("User not found"));

        useCase.execute(USER, SecurityNotice.PASSWORD_CHANGED);

        verifyNoInteractions(queueEmail);
    }
}
