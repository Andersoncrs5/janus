package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.mapper.UserRoleMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.domain.event.UserRoleChanged;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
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

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CreateUserRoleUseCase")
class CreateUserRoleUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final CreateUserRoleDTO DTO =
            new CreateUserRoleDTO(UUID.randomUUID(), UUID.randomUUID(), OffsetDateTime.now().plusDays(1));

    @Mock
    UserRoleRepository repository;

    @Spy
    UserRoleMapper mapper = Mappers.getMapper(UserRoleMapper.class);

    @Mock
    RoleRepository roleRepository;

    @Mock
    PrivilegeGuard privilegeGuard;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    CreateUserRoleUseCase useCase;

    @Captor
    ArgumentCaptor<UserRoleEntity> assignment;

    private final RoleEntity role = RoleEntity.builder().id(DTO.roleId()).slug("support").build();

    private void givenAllowedRole() {
        when(roleRepository.findById(DTO.roleId())).thenReturn(Optional.of(role));
        when(privilegeGuard.checkAssignment(role, OPERATOR)).thenReturn(Result.ok());
    }

    @Test
    @DisplayName("checks the operator, assigns the role, records who did it and tells the others")
    void assigns() {
        givenAllowedRole();
        when(repository.insert(any())).thenAnswer(call -> call.getArgument(0));

        Result<UserRoleEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(201);
        InOrder order = inOrder(roleRepository, privilegeGuard, repository, events);
        order.verify(roleRepository).findById(DTO.roleId());
        order.verify(privilegeGuard).checkAssignment(role, OPERATOR);
        order.verify(repository).insert(assignment.capture());
        order.verify(events).fire(new UserRoleChanged(DTO.userId(), DTO.roleId(), Change.CREATED));
        assertThat(assignment.getValue())
                .returns(DTO.userId(), UserRoleEntity::getUserId)
                .returns(DTO.roleId(), UserRoleEntity::getRoleId)
                .returns(DTO.expiresAt(), UserRoleEntity::getExpiresAt)
                .returns(OPERATOR.userId(), UserRoleEntity::getAssignedById);
    }

    @Test
    @DisplayName("repeats the answer of the guard when it refuses")
    void refused() {
        when(roleRepository.findById(DTO.roleId())).thenReturn(Optional.of(role));
        when(privilegeGuard.checkAssignment(role, OPERATOR)).thenReturn(Result.forbidden("Not you"));

        Result<UserRoleEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getError()).isEqualTo("Not you");
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("refuses an operator who assigns a role to themselves")
    void selfAssignment() {
        Caller themselves = Caller.builder().userId(DTO.userId()).build();

        assertThat(useCase.execute(DTO, themselves).getStatus()).isEqualTo(403);

        verifyNoInteractions(roleRepository, privilegeGuard, repository);
    }

    @Test
    @DisplayName("refuses a role that is inactive or does not exist")
    void unusableRole() {
        role.setIsActive(false);
        when(roleRepository.findById(DTO.roleId())).thenReturn(Optional.of(role)).thenReturn(Optional.empty());

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(400);
        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(404);
        verifyNoInteractions(privilegeGuard, repository);
    }

    @Test
    @DisplayName("names the user of the request when that user does not exist")
    void unknownUser() {
        givenAllowedRole();
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.FOREIGN_KEY, "fk_user_roles_user"));

        Result<UserRoleEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getError()).contains(DTO.userId().toString());
    }

    @Test
    @DisplayName("is a conflict when the user already has the role")
    void alreadyAssigned() {
        givenAllowedRole();
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, "uk_user_roles_active"));

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(409);
    }
}
