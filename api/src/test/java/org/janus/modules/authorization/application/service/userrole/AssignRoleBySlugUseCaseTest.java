package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.domain.event.UserRoleChanged;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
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
@DisplayName("AssignRoleBySlugUseCase")
class AssignRoleBySlugUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final RoleEntity ROLE = RoleEntity.builder().id(UUID.randomUUID()).slug("user").build();

    @Mock
    RoleRepository roleRepository;

    @Mock
    UserRoleRepository repository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    AssignRoleBySlugUseCase useCase;

    @Captor
    ArgumentCaptor<UserRoleEntity> assignment;

    @Test
    @DisplayName("assigns the role, with nobody as the operator, and tells the others")
    void assigns() {
        when(roleRepository.findBySlug("user")).thenReturn(Optional.of(ROLE));
        when(repository.existsByUserIdAndRoleId(USER, ROLE.getId())).thenReturn(false);

        assertThat(useCase.execute(USER, "user").isSuccess()).isTrue();

        InOrder order = inOrder(roleRepository, repository, events);
        order.verify(roleRepository).findBySlug("user");
        order.verify(repository).existsByUserIdAndRoleId(USER, ROLE.getId());
        order.verify(repository).insert(assignment.capture());
        order.verify(events).fire(new UserRoleChanged(USER, ROLE.getId(), Change.CREATED));
        assertThat(assignment.getValue())
                .returns(USER, UserRoleEntity::getUserId)
                .returns(ROLE.getId(), UserRoleEntity::getRoleId)
                .returns(null, UserRoleEntity::getExpiresAt)
                .returns(null, UserRoleEntity::getAssignedById);
    }

    @Test
    @DisplayName("leaves alone a user who already has the role")
    void alreadyAssigned() {
        when(roleRepository.findBySlug("user")).thenReturn(Optional.of(ROLE));
        when(repository.existsByUserIdAndRoleId(USER, ROLE.getId())).thenReturn(true);

        assertThat(useCase.execute(USER, "user").isSuccess()).isTrue();
        verify(repository, never()).insert(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("is not found when there is no such role")
    void unknownRole() {
        when(roleRepository.findBySlug("user")).thenReturn(Optional.empty());

        Result<Void> result = useCase.execute(USER, "user");

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getError()).isEqualTo("The role 'user' does not exist");
        verifyNoInteractions(repository);
    }
}
