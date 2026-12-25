package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.domain.event.PermissionChanged;
import org.janus.modules.authorization.port.out.PermissionRepository;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RestorePermissionByIdUseCase")
class RestorePermissionByIdUseCaseTest {

    private static final UUID ID = UUID.randomUUID();

    @Mock
    PermissionRepository repository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    RestorePermissionByIdUseCase useCase;

    @Test
    @DisplayName("brings the permission back and tells the others that it exists again")
    void restores() {
        when(repository.restoreById(ID)).thenReturn(1);

        assertThat(useCase.execute(ID).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).restoreById(ID);
        order.verify(events).fire(new PermissionChanged(ID, Change.CREATED));
    }

    @Test
    @DisplayName("is not found when no such permission was deleted")
    void unknown() {
        when(repository.restoreById(ID)).thenReturn(0);

        assertThat(useCase.execute(ID))
                .returns(404, Result::getStatus)
                .returns("Permission not found or not deleted with ID: " + ID, Result::getError);
        verifyNoInteractions(events);
    }
}
