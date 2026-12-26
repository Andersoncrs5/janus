package org.janus.modules.authorization.application.service.group;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.GroupRoleGiven;
import org.janus.modules.authorization.domain.event.GroupRoleTaken;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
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
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageGroupRolesUseCase")
class ManageGroupRolesUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID GROUP = UUID.randomUUID();
    private static final UUID ROLE = UUID.randomUUID();

    @Mock
    GroupRepository repository;

    @Mock
    RoleRepository roles;

    @Mock
    PrivilegeGuard privilegeGuard;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ManageGroupRolesUseCase useCase;

    private final RoleEntity role = RoleEntity.builder().id(ROLE).slug("invoices").build();

    private void givenGroupAndRole() {
        when(repository.findByIdForUpdate(GROUP)).thenReturn(Optional.of(new GroupEntity()));
        when(roles.findById(ROLE)).thenReturn(Optional.of(role));
    }

    @Test
    @DisplayName("locks the group, checks the operator, gives the role, records who did it and tells the others")
    void gives() {
        givenGroupAndRole();
        when(privilegeGuard.checkAssignment(role, OPERATOR)).thenReturn(Result.ok());
        when(repository.addRole(GROUP, ROLE, OPERATOR.userId())).thenReturn(true).thenReturn(false);

        assertThat(useCase.give(GROUP, ROLE, OPERATOR).isSuccess()).isTrue();
        assertThat(useCase.give(GROUP, ROLE, OPERATOR).isSuccess()).as("it is fine to ask again").isTrue();

        InOrder order = inOrder(repository, privilegeGuard, events);
        order.verify(repository).findByIdForUpdate(GROUP);
        order.verify(privilegeGuard).checkAssignment(role, OPERATOR);
        order.verify(repository).addRole(GROUP, ROLE, OPERATOR.userId());
        order.verify(events).fire(new GroupRoleGiven(GROUP, ROLE));
        verifyNoMoreInteractions(events);
    }

    @Test
    @DisplayName("lets nobody give a role to a group where they are, which would give it to themselves")
    void givesNothingToTheirOwn() {
        when(repository.isMember(GROUP, OPERATOR.userId())).thenReturn(true);

        assertThat(useCase.give(GROUP, ROLE, OPERATOR).getStatus()).isEqualTo(403);

        verify(repository, never()).addRole(any(), any(), any());
        verifyNoInteractions(privilegeGuard, events);
    }

    @Test
    @DisplayName("repeats the answer of the guard when it refuses")
    void refused() {
        givenGroupAndRole();
        when(privilegeGuard.checkAssignment(role, OPERATOR)).thenReturn(Result.forbidden("Not you"));
        when(privilegeGuard.checkRevocation(role, OPERATOR)).thenReturn(Result.forbidden("Not you either"));

        assertThat(useCase.give(GROUP, ROLE, OPERATOR).getError()).isEqualTo("Not you");
        assertThat(useCase.take(GROUP, ROLE, OPERATOR).getError()).isEqualTo("Not you either");

        verify(repository, never()).addRole(any(), any(), any());
        verify(repository, never()).removeRole(any(), any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("gives no role that is turned off, which nobody could compare with what the operator may do later")
    void inactive() {
        givenGroupAndRole();
        role.setIsActive(false);

        assertThat(useCase.give(GROUP, ROLE, OPERATOR).getStatus()).isEqualTo(400);
        verifyNoInteractions(privilegeGuard, events);
    }

    @Test
    @DisplayName("takes a role from the group and tells the others")
    void takes() {
        givenGroupAndRole();
        when(privilegeGuard.checkRevocation(role, OPERATOR)).thenReturn(Result.ok());
        when(repository.removeRole(GROUP, ROLE)).thenReturn(true).thenReturn(false);

        assertThat(useCase.take(GROUP, ROLE, OPERATOR).isSuccess()).isTrue();
        assertThat(useCase.take(GROUP, ROLE, OPERATOR).getStatus()).as("it is gone already").isEqualTo(404);

        verify(events).fire(new GroupRoleTaken(GROUP, ROLE));
        verifyNoMoreInteractions(events);
    }

    @Test
    @DisplayName("says when there is no such group or role")
    void unknown() {
        when(repository.findByIdForUpdate(GROUP)).thenReturn(Optional.empty())
                .thenReturn(Optional.of(new GroupEntity()));
        when(roles.findById(ROLE)).thenReturn(Optional.empty());

        assertThat(useCase.give(GROUP, ROLE, OPERATOR).getError()).isEqualTo("Group not found");
        assertThat(useCase.give(GROUP, ROLE, OPERATOR).getError()).isEqualTo("Role not found");
        assertThat(useCase.findAll(GROUP).getStatus()).isEqualTo(404);
    }
}
