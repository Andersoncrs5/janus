package org.janus.modules.alert.application.service.notice;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.email.EmailMessage;
import org.janus.modules.notification.port.in.email.IQueueEmailUseCase;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ConfirmedMailboxes")
class ConfirmedMailboxesTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    IFindUserByIdUseCase findUser;
    @Mock
    IQueueEmailUseCase queueEmail;
    @InjectMocks
    ConfirmedMailboxes mailboxes;

    private static UserEntity user(boolean verified) {
        return UserEntity.builder().id(USER).email("ana@janus.org").isEmailVerified(verified).build();
    }

    @Test
    @DisplayName("get what is new, and what to do about it, during a day")
    void writes() {
        when(findUser.execute(USER)).thenReturn(Result.ok(user(true)));

        mailboxes.write(USER, "News", List.of("Something happened."), "Do something.");

        verify(queueEmail).execute(
                new EmailMessage("ana@janus.org", "News", List.of("Something happened."), null, List.of("Do something.")),
                Duration.ofDays(1));
    }

    static Stream<Arguments> others() {
        return Stream.of(
                argumentSet("the user did not confirm, because it may belong to somebody else", Result.ok(user(false))),
                argumentSet("is of nobody anymore", Result.notFound("User not found")));
    }

    @ParameterizedTest
    @MethodSource("others")
    @DisplayName("are not the ones that")
    void others(Result<UserEntity> user) {
        when(findUser.execute(USER)).thenReturn(user);

        mailboxes.write(USER, "News", List.of("Something happened."), "Do something.");

        verifyNoInteractions(queueEmail);
    }
}
