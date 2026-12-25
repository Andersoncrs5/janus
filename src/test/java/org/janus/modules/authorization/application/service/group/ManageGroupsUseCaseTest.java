package org.janus.modules.authorization.application.service.group;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.group.CreateGroupDTO;
import org.janus.modules.authorization.application.dto.group.UpdateGroupDTO;
import org.janus.modules.authorization.application.mapper.GroupMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.GroupChanged;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.janus.support.Snapshots.changeFinder;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageGroupsUseCase")
class ManageGroupsUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID ID = UUID.randomUUID();

    @Mock
    GroupRepository repository;

    @Mock
    RoleRepository roles;

    @Mock
    PrivilegeGuard privilegeGuard;

    @Spy
    GroupMapper mapper = Mappers.getMapper(GroupMapper.class);

    @Spy
    ChangeFinder changes = changeFinder();

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ManageGroupsUseCase useCase;

    @Captor
    ArgumentCaptor<GroupEntity> saved;

    @Captor
    ArgumentCaptor<GroupChanged> told;

    private final GroupEntity group = GroupEntity.builder().id(ID).name("Finance").description("Money").build();
    private final List<RoleEntity> given = List.of(RoleEntity.builder().slug("invoices").build());

    private void givenGroup() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(group));
    }

    private static UpdateGroupDTO change(String name, Boolean isProvisioned) {
        return new UpdateGroupDTO(name, null, isProvisioned);
    }

    @Test
    @DisplayName("creates a group of the operators unless they say something else, and tells the others")
    void creates() {
        when(repository.insert(any())).thenReturn(group);

        assertThat(useCase.create(new CreateGroupDTO("Finance", "Money", null)).getStatus()).isEqualTo(201);
        assertThat(useCase.create(new CreateGroupDTO("Sales", null, true)).getStatus()).isEqualTo(201);

        verify(repository, times(2)).insert(saved.capture());
        assertThat(saved.getAllValues())
                .extracting(GroupEntity::getName, GroupEntity::getDescription, GroupEntity::getIsProvisioned)
                .containsExactly(tuple("Finance", "Money", false), tuple("Sales", null, true));
        verify(events, times(2)).fire(new GroupChanged(ID, Change.CREATED));
    }

    @ParameterizedTest
    @CsvSource({
            "uk_groups_name_active, Group already exists with this name",
            "uk_groups_external_id_active, Group already exists with this external id",
    })
    @DisplayName("says what another group has already")
    void taken(String constraint, String message) {
        when(repository.insert(any())).thenThrow(violationOf(Kind.UNIQUE, constraint));

        assertThat(useCase.create(new CreateGroupDTO("Finance", null, null)))
                .returns(409, Result::getStatus)
                .returns(message, Result::getError);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("locks a group, changes only what came and tells what is different")
    void updates() {
        givenGroup();
        when(repository.save(group)).thenReturn(group);

        assertThat(useCase.update(ID, change("Accounting", null), OPERATOR).getStatus()).isEqualTo(200);

        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).save(saved.capture());
        order.verify(events).fire(told.capture());
        assertThat(saved.getValue())
                .returns("Accounting", GroupEntity::getName)
                .returns("Money", GroupEntity::getDescription);
        assertThat(told.getValue().changes()).containsExactly(new FieldChange("name", "Finance", "Accounting"));
        verifyNoInteractions(privilegeGuard);
    }

    @Test
    @DisplayName("tells nothing when everything is as before")
    void sameAsBefore() {
        givenGroup();
        when(repository.save(group)).thenReturn(group);

        assertThat(useCase.update(ID, change("Finance", false), OPERATOR).isSuccess()).isTrue();

        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("lets another system give the roles of a group only when the operator could give them to anybody")
    void handover() {
        givenGroup();
        when(roles.findByGroupId(ID)).thenReturn(given);
        when(privilegeGuard.checkAssignments(given, OPERATOR)).thenReturn(Result.forbidden("Not you"));

        assertThat(useCase.update(ID, change(null, true), OPERATOR))
                .returns(403, Result::getStatus)
                .returns("Not you", Result::getError);
        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("needs no more than the permission to take a group back from another system")
    void takesBack() {
        group.setIsProvisioned(true);
        givenGroup();
        when(repository.save(group)).thenReturn(group);

        assertThat(useCase.update(ID, change(null, false), OPERATOR).isSuccess()).isTrue();

        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getIsProvisioned()).isFalse();
        verifyNoInteractions(privilegeGuard);
    }

    @Test
    @DisplayName("deletes a group whose roles the operator may take, and tells the others")
    void deletes() {
        givenGroup();
        when(roles.findByGroupId(ID)).thenReturn(given);
        when(privilegeGuard.checkRevocations(given, OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.delete(ID, OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(repository, privilegeGuard, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(privilegeGuard).checkRevocations(given, OPERATOR);
        order.verify(repository).deleteById(ID);
        order.verify(events).fire(new GroupChanged(ID, Change.DELETED));
    }

    @Test
    @DisplayName("leaves a group alone whose roles the operator may not take")
    void refusesToDelete() {
        givenGroup();
        when(roles.findByGroupId(ID)).thenReturn(given);
        when(privilegeGuard.checkRevocations(given, OPERATOR)).thenReturn(Result.forbidden("Not you"));

        assertThat(useCase.delete(ID, OPERATOR).getStatus()).isEqualTo(403);

        verify(repository, never()).deleteById(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("says when there is no such group")
    void unknown() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThat(useCase.find(ID).getStatus()).isEqualTo(404);
        assertThat(useCase.update(ID, change("Sales", null), OPERATOR).getStatus()).isEqualTo(404);
        assertThat(useCase.delete(ID, OPERATOR).getStatus()).isEqualTo(404);
        verifyNoInteractions(events, privilegeGuard);
    }
}
