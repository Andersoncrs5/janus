package org.janus.modules.alert.application.service.notice;

import org.janus.modules.authorization.port.in.access.IFindUsersWithPermissionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.notification.domain.message.Notification;
import org.janus.modules.notification.domain.message.Notification.NotificationBuilder;
import org.janus.modules.reliability.domain.event.DeadLettersFound;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.list;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("TellOfDeadLettersUseCase")
class TellOfDeadLettersUseCaseTest {

    @Mock
    IFindUsersWithPermissionUseCase findUsers;
    @Mock
    IFindUserByIdUseCase findUser;
    @Mock
    Notifier notifier;
    @Captor
    ArgumentCaptor<NotificationBuilder> news;
    @InjectMocks
    TellOfDeadLettersUseCase useCase;

    private UUID operator(boolean isActive) {
        UserEntity user = UserEntity.builder().id(UUID.randomUUID()).isActive(isActive).build();
        when(findUser.execute(user.getId())).thenReturn(Result.ok(user));
        return user.getId();
    }

    @Test
    @DisplayName("tells everybody who may see the letters how many there are, and what to do")
    void tells() {
        UUID ana = operator(true);
        UUID bia = operator(true);
        when(findUsers.execute("dead-letters:read")).thenReturn(List.of(ana, bia));

        useCase.execute(new DeadLettersFound(4, List.of("emails", "events")));

        InOrder order = inOrder(notifier);
        order.verify(notifier).tell(eq(ana), news.capture());
        order.verify(notifier).tell(eq(bia), news.capture());
        assertThat(news.getAllValues()).extracting(NotificationBuilder::build).allSatisfy(notification ->
                assertThat(notification)
                        .returns("dead-letters", Notification::template)
                        .returns(false, Notification::urgent)
                        .returns("Something could not be delivered", Notification::subject)
                        .returns(List.of("Janus gave up 4 messages for other systems or people, from these queues: "
                                + "emails, events. Nobody tries them anymore."), Notification::text)
                        .returns(Map.of("howMany", 4L, "queues", List.of("emails", "events")), Notification::facts)
                        .extracting(Notification::advice, list(String.class)).singleElement().asString()
                        .contains("/v1/dead-letter"));
    }

    @Test
    @DisplayName("speaks of one message when it is only one")
    void single() {
        UUID ana = operator(true);
        when(findUsers.execute("dead-letters:read")).thenReturn(List.of(ana));

        useCase.execute(new DeadLettersFound(1, List.of("events")));

        verify(notifier).tell(eq(ana), news.capture());
        assertThat(news.getValue().build().text()).containsExactly("Janus gave up 1 message for another system or "
                + "somebody, from this queue: events. Nobody tries it anymore.");
    }

    @Test
    @DisplayName("tells nothing to an operator who may not log in anymore")
    void inactive() {
        UUID former = operator(false);
        when(findUsers.execute("dead-letters:read")).thenReturn(List.of(former));

        useCase.execute(new DeadLettersFound(1, List.of("events")));

        verifyNoInteractions(notifier);
    }
}
