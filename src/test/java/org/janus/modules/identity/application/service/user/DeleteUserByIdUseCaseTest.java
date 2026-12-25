package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.event.Event;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserDeleted;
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

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("DeleteUserByIdUseCase")
class DeleteUserByIdUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    UserRepository repository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    DeleteUserByIdUseCase useCase;

    @Test
    @DisplayName("deletes the user and tells the other modules")
    void deletes() {
        when(repository.findByIdForUpdate(USER)).thenReturn(Optional.of(new UserEntity()));

        assertThat(useCase.execute(USER).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(USER);
        order.verify(repository).deleteById(USER);
        order.verify(events).fire(new UserDeleted(USER));
    }

    @Test
    @DisplayName("tells nobody when there is no such user")
    void unknownUser() {
        when(repository.findByIdForUpdate(USER)).thenReturn(Optional.empty());

        assertThat(useCase.execute(USER))
                .returns(404, Result::getStatus)
                .returns("User not found", Result::getError);
        verifyNoInteractions(events);
    }
}
