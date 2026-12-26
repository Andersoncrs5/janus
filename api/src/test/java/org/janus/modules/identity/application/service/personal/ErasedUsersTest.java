package org.janus.modules.identity.application.service.personal;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.domain.event.UserErased;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.out.PersonalDataRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ErasedUsers")
class ErasedUsersTest {

    private static final UUID ANA = UUID.randomUUID();

    @Mock
    UserRepository users;
    @Mock
    IDeleteUserByIdUseCase deleteUser;
    @Mock
    PersonalDataRepository personalData;
    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ErasedUsers erasedUsers;

    @Test
    @DisplayName("deletes the account before it forgets the user, so that everything that ends with it ends")
    void activeUser() {
        when(users.existsById(ANA)).thenReturn(true);
        when(users.isWaitingForErasure(ANA)).thenReturn(true);

        assertThat(erasedUsers.add(ANA).isSuccess()).isTrue();

        InOrder order = inOrder(deleteUser, users, personalData, events);
        order.verify(deleteUser).execute(ANA);
        order.verify(users).isWaitingForErasure(ANA);
        order.verify(personalData).erase(ANA);
        order.verify(events).fire(new UserErased(ANA));
    }

    @Test
    @DisplayName("does not delete again who was deleted before")
    void deletedUser() {
        when(users.isWaitingForErasure(ANA)).thenReturn(true);

        assertThat(erasedUsers.add(ANA).isSuccess()).isTrue();

        verifyNoInteractions(deleteUser);
        InOrder order = inOrder(personalData, events);
        order.verify(personalData).erase(ANA);
        order.verify(events).fire(new UserErased(ANA));
    }

    @Test
    @DisplayName("forgets nobody twice, and nobody who never was there")
    void unknownUser() {
        assertThat(erasedUsers.add(ANA))
                .returns(404, Result::getStatus)
                .returns("User not found", Result::getError);

        verifyNoInteractions(deleteUser, personalData, events);
    }
}
