package org.janus.modules.alert.application.service.notice;

import org.janus.modules.alert.domain.notice.SecurityNotice;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("SendNoticeUseCase")
class SendNoticeUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    ConfirmedMailboxes mailboxes;
    @Spy
    TestClock clock = new TestClock();
    @InjectMocks
    SendNoticeUseCase useCase;

    @ParameterizedTest
    @EnumSource(SecurityNotice.class)
    @DisplayName("tells the user what happened, when, and what to do if it was not them")
    void tells(SecurityNotice notice) {
        useCase.execute(USER, notice);

        verify(mailboxes).write(USER, notice.subject(),
                List.of(notice.text(), "It happened on 1 January 2030 at 00:00 UTC."), notice.advice());
    }
}
