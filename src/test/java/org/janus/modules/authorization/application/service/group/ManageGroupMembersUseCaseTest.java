package org.janus.modules.authorization.application.service.group;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.group.GroupMemberFilterDTO;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.GroupMemberChanged;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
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

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageGroupMembersUseCase")
class ManageGroupMembersUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID GROUP = UUID.randomUUID();
    private static final UUID USER = UUID.randomUUID();

    @Mock
    GroupRepository repository;

    @Mock
    RoleRepository roles;

    @Mock
    PrivilegeGuard privilegeGuard;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ManageGroupMembersUseCase useCase;

    private final GroupEntity group = GroupEntity.builder().id(GROUP).name("Finance").build();
    private final List<RoleEntity> given = List.of(RoleEntity.builder().slug("invoices").build());

    private void givenGroup() {
        when(repository.findByIdForUpdate(GROUP)).thenReturn(Optional.of(group));
        when(roles.findByGroupId(GROUP)).thenReturn(given);
    }

    @Test
    @DisplayName("locks the group, checks its roles, adds the user, records who did it and tells the others")
    void adds() {
        givenGroup();
        when(privilegeGuard.checkAssignments(given, OPERATOR)).thenReturn(Result.ok());
        when(repository.addMember(GROUP, USER, OPERATOR.userId())).thenReturn(true);

        assertThat(useCase.add(GROUP, USER, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(repository, privilegeGuard, events);
        order.verify(repository).findByIdForUpdate(GROUP);
        order.verify(privilegeGuard).checkAssignments(given, OPERATOR);
        order.verify(repository).addMember(GROUP, USER, OPERATOR.userId());
        order.verify(repository).save(group);
        order.verify(events).fire(new GroupMemberChanged(USER, GROUP, Change.CREATED));
    }

    @Test
    @DisplayName("tells nobody when the user already was in the group")
    void addsAgain() {
        givenGroup();
        when(privilegeGuard.checkAssignments(given, OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.add(GROUP, USER, OPERATOR).isSuccess()).isTrue();

        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("says when there is no such user")
    void unknownUser() {
        givenGroup();
        when(privilegeGuard.checkAssignments(given, OPERATOR)).thenReturn(Result.ok());
        when(repository.addMember(GROUP, USER, OPERATOR.userId()))
                .thenThrow(violationOf(Kind.FOREIGN_KEY, "fk_group_members_user"));

        assertThat(useCase.add(GROUP, USER, OPERATOR))
                .returns(404, Result::getStatus)
                .returns("User not found", Result::getError);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("lets nobody add themselves")
    void addsNobodyToTheirOwn() {
        assertThat(useCase.add(GROUP, OPERATOR.userId(), OPERATOR).getStatus()).isEqualTo(403);

        verifyNoInteractions(repository, privilegeGuard, events);
    }

    @Test
    @DisplayName("repeats the answer of the guard when it refuses")
    void refused() {
        givenGroup();
        when(privilegeGuard.checkAssignments(given, OPERATOR)).thenReturn(Result.forbidden("Not you"));
        when(privilegeGuard.checkRevocations(given, OPERATOR)).thenReturn(Result.forbidden("Not you either"));

        assertThat(useCase.add(GROUP, USER, OPERATOR).getError()).isEqualTo("Not you");
        assertThat(useCase.remove(GROUP, USER, OPERATOR).getError()).isEqualTo("Not you either");

        verify(repository, never()).addMember(any(), any(), any());
        verify(repository, never()).removeMember(any(), any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("takes a user out and tells the others")
    void removes() {
        givenGroup();
        when(privilegeGuard.checkRevocations(given, OPERATOR)).thenReturn(Result.ok());
        when(repository.removeMember(GROUP, USER)).thenReturn(true).thenReturn(false);

        assertThat(useCase.remove(GROUP, USER, OPERATOR).isSuccess()).isTrue();
        assertThat(useCase.remove(GROUP, USER, OPERATOR).getStatus()).as("the user is out already").isEqualTo(404);

        InOrder order = inOrder(repository, events);
        order.verify(repository).removeMember(GROUP, USER);
        order.verify(repository).save(group);
        order.verify(events).fire(new GroupMemberChanged(USER, GROUP, Change.DELETED));
        verifyNoMoreInteractions(events);
    }

    @Test
    @DisplayName("does not touch a group whose members another system decides")
    void provisioned() {
        group.setIsProvisioned(true);
        when(repository.findByIdForUpdate(GROUP)).thenReturn(Optional.of(group));

        assertThat(List.of(useCase.add(GROUP, USER, OPERATOR), useCase.remove(GROUP, USER, OPERATOR)))
                .allSatisfy(result -> assertThat(result)
                        .returns(409, Result::getStatus)
                        .returns("provisioned_group", Result::getCode));
        verifyNoInteractions(privilegeGuard, events);
    }

    @Test
    @DisplayName("says when there is no such group")
    void unknownGroup() {
        when(repository.findByIdForUpdate(GROUP)).thenReturn(Optional.empty());

        assertThat(useCase.add(GROUP, USER, OPERATOR).getStatus()).isEqualTo(404);
        assertThat(useCase.remove(GROUP, USER, OPERATOR).getStatus()).isEqualTo(404);
        assertThat(useCase.findAll(GROUP, new GroupMemberFilterDTO()).getStatus()).isEqualTo(404);
    }

    @Test
    @DisplayName("takes a user who is gone out of all groups, and tells about each of them")
    void removesFromAll() {
        UUID other = UUID.randomUUID();
        when(repository.removeFromAll(USER)).thenReturn(List.of(GROUP, other));

        useCase.removeFromAll(USER);

        verify(events).fire(new GroupMemberChanged(USER, GROUP, Change.DELETED));
        verify(events).fire(new GroupMemberChanged(USER, other, Change.DELETED));
    }
}
