package org.janus.modules.authorization.application.service.group;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.group.ProvisionGroupDTO;
import org.janus.modules.authorization.application.mapper.GroupMapper;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.event.GroupChanged;
import org.janus.modules.authorization.domain.event.GroupMemberChanged;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
@DisplayName("ProvisionGroupsUseCase")
class ProvisionGroupsUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID ID = UUID.randomUUID();
    private static final UUID ANA = UUID.randomUUID();
    private static final UUID BEA = UUID.randomUUID();
    private static final UUID CAIO = UUID.randomUUID();

    @Mock
    GroupRepository repository;

    @Spy
    GroupMapper mapper = Mappers.getMapper(GroupMapper.class);

    @Spy
    ChangeFinder changes = changeFinder();

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ProvisionGroupsUseCase useCase;

    @Captor
    ArgumentCaptor<GroupEntity> saved;

    @Captor
    ArgumentCaptor<DomainEvent> told;

    private final GroupEntity group =
            GroupEntity.builder().id(ID).name("Finance").externalId("42").isProvisioned(true).build();

    private void givenGroup(UUID... members) {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(group));
        when(repository.findMemberIds(ID)).thenReturn(Set.of(members));
    }

    private static ProvisionGroupDTO finance(UUID... members) {
        return new ProvisionGroupDTO("Finance", "42", Set.of(members));
    }

    @Nested
    @DisplayName("creates a group")
    class Creates {

        @Test
        @DisplayName("that belongs to the other system, with its members, and tells the others about each of them")
        void creates() {
            when(repository.insert(any())).thenReturn(group);
            when(repository.addMembers(ID, Set.of(ANA, BEA), OPERATOR.userId())).thenReturn(Set.of(ANA, BEA));

            assertThat(useCase.create(new ProvisionGroupDTO(" Finance ", "42", Set.of(ANA, BEA)), OPERATOR))
                    .returns(201, Result::getStatus)
                    .returns(group, Result::getData);

            verify(repository).insert(saved.capture());
            assertThat(saved.getValue())
                    .returns("Finance", GroupEntity::getName)
                    .returns("42", GroupEntity::getExternalId)
                    .returns(true, GroupEntity::getIsProvisioned);
            verify(events, times(3)).fire(told.capture());
            assertThat(told.getAllValues()).first().isEqualTo(new GroupChanged(ID, Change.CREATED));
            assertThat(told.getAllValues()).contains(
                    new GroupMemberChanged(ANA, ID, Change.CREATED), new GroupMemberChanged(BEA, ID, Change.CREATED));
        }

        @Test
        @DisplayName("only when no other one has the name")
        void taken() {
            when(repository.insert(any())).thenThrow(violationOf(Kind.UNIQUE, "uk_groups_name_active"));

            assertThat(useCase.create(finance(), OPERATOR)).returns(409, Result::getStatus);
            verifyNoInteractions(events);
        }
    }

    @Nested
    @DisplayName("replaces a group")
    class Replaces {

        @Test
        @DisplayName("by what the other system says, and changes only what is different")
        void members() {
            givenGroup(ANA, BEA);
            when(repository.save(group)).thenReturn(group);
            when(repository.addMembers(ID, Set.of(CAIO), OPERATOR.userId())).thenReturn(Set.of(CAIO));
            when(repository.removeMembers(ID, Set.of(ANA))).thenReturn(Set.of(ANA));

            assertThat(useCase.replace(ID, finance(BEA, CAIO), OPERATOR).getData()).isSameAs(group);

            InOrder order = inOrder(repository, events);
            order.verify(repository).findByIdForUpdate(ID);
            order.verify(repository).findMemberIds(ID);
            order.verify(repository).save(group);
            order.verify(repository).addMembers(ID, Set.of(CAIO), OPERATOR.userId());
            order.verify(events).fire(new GroupMemberChanged(CAIO, ID, Change.CREATED));
            order.verify(repository).removeMembers(ID, Set.of(ANA));
            order.verify(events).fire(new GroupMemberChanged(ANA, ID, Change.DELETED));
            order.verifyNoMoreInteractions();
        }

        @Test
        @DisplayName("and tells which of its fields are different")
        void fields() {
            givenGroup(ANA);
            when(repository.save(group)).thenReturn(group);
            when(repository.addMembers(ID, Set.of(), OPERATOR.userId())).thenReturn(Set.of());
            when(repository.removeMembers(ID, Set.of())).thenReturn(Set.of());

            useCase.replace(ID, new ProvisionGroupDTO("Accounting", null, Set.of(ANA)), OPERATOR);

            verify(events).fire(told.capture());
            assertThat(told.getValue()).isInstanceOfSatisfying(GroupChanged.class, event -> assertThat(event.changes())
                    .containsExactlyInAnyOrder(
                            new FieldChange("name", "Finance", "Accounting"),
                            new FieldChange("externalId", "42", null)));
        }

        @Test
        @DisplayName("without a write when nothing is different")
        void same() {
            givenGroup(ANA, BEA);

            assertThat(useCase.replace(ID, finance(BEA, ANA), OPERATOR).getData()).isSameAs(group);

            verify(repository, never()).save(any());
            verify(repository, never()).addMembers(any(), any(), any());
            verifyNoInteractions(events);
        }

        @Test
        @DisplayName("but adds nobody who does not exist")
        void unknownUser() {
            givenGroup(ANA);
            when(repository.save(group)).thenReturn(group);
            when(repository.addMembers(ID, Set.of(BEA), OPERATOR.userId())).thenReturn(Set.of());

            assertThat(useCase.replace(ID, finance(ANA, BEA), OPERATOR))
                    .returns(400, Result::getStatus)
                    .returns("There is no user " + BEA, Result::getError);
            verifyNoInteractions(events);
        }

        @Test
        @DisplayName("but does not add the account whose key the other system uses")
        void itself() {
            givenGroup();
            when(repository.save(group)).thenReturn(group);

            assertThat(useCase.replace(ID, finance(OPERATOR.userId()), OPERATOR)).returns(403, Result::getStatus);
            verify(repository, never()).addMembers(any(), any(), any());
            verifyNoInteractions(events);
        }
    }

    @Test
    @DisplayName("deletes a group and tells the others")
    void deletes() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(group));

        assertThat(useCase.delete(ID).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).deleteById(ID);
        order.verify(events).fire(new GroupChanged(ID, Change.DELETED));
    }

    @Test
    @DisplayName("knows no group that only the operators of Janus look after")
    void groupOfOperators() {
        group.setIsProvisioned(false);
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(group));

        assertThat(useCase.replace(ID, finance(), OPERATOR)).returns(404, Result::getStatus);
        assertThat(useCase.delete(ID)).returns(404, Result::getStatus);

        verify(repository, never()).save(any());
        verify(repository, never()).deleteById(any());
        verifyNoInteractions(events);
    }
}
