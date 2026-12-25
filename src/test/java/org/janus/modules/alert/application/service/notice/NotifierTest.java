package org.janus.modules.alert.application.service.notice;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.port.in.message.INotifyUseCase;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Notifier")
class NotifierTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IFindUserByIdUseCase findUser;
    @Mock
    INotifyUseCase notifyUser;
    @InjectMocks
    Notifier notifier;

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {"true, ana@janus.org", "false, none"})
    @DisplayName("tells the user the news of the day, by e-mail only when the address is known to be theirs")
    void tells(boolean confirmed, String email) {
        when(findUser.execute(USER)).thenReturn(Result.ok(
                UserEntity.builder().id(USER).email("ana@janus.org").isEmailVerified(confirmed).build()));

        notifier.tell(USER, Notification.builder().template("news").subject("News"));

        verify(notifyUser).execute(Notification.builder().template("news").subject("News")
                .userId(USER).email(email).usefulFor(Duration.ofDays(1)).build());
    }

    @Test
    @DisplayName("tells nothing about somebody who is gone")
    void gone() {
        when(findUser.execute(USER)).thenReturn(Result.notFound("User not found"));

        notifier.tell(USER, Notification.builder().template("news"));

        verifyNoInteractions(notifyUser);
    }
}
