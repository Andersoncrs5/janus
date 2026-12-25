package org.janus.modules.authorization.application.service.role;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.RoleChanged;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("DeleteRoleByIdUseCase")
class DeleteRoleByIdUseCaseTest {

    private static final UUID ID = UUID.randomUUID();

    @Mock
    RoleRepository repository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    DeleteRoleByIdUseCase useCase;

    @Test
    @DisplayName("deletes a role that was created by an operator, and tells the others")
    void deletes() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(RoleEntity.builder().id(ID).build()));

        assertThat(useCase.execute(ID).getStatus()).isEqualTo(200);

        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).deleteById(ID);
        order.verify(events).fire(new RoleChanged(ID, Change.DELETED));
    }

    @Test
    @DisplayName("refuses a role of the system")
    void systemRole() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(RoleEntity.builder().id(ID).isSystem(true).build()));

        Result<Void> result = useCase.execute(ID);

        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getError()).isEqualTo("System roles cannot be deleted");
        verify(repository, never()).deleteById(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("is not found when there is no such role")
    void unknownRole() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        assertThat(useCase.execute(ID).getStatus()).isEqualTo(404);
        verify(repository, never()).deleteById(any());
    }
}
