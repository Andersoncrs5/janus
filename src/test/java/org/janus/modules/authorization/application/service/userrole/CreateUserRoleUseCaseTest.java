package org.janus.modules.authorization.application.service.userrole;

import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.mapper.UserRoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.in.role.IFindRoleByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindRoleNamesByUserIdUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateUserRoleUseCase")
class CreateUserRoleUseCaseTest {

    private static final UUID OPERATOR = UUID.randomUUID();
    private static final CreateUserRoleDTO DTO =
            new CreateUserRoleDTO(UUID.randomUUID(), UUID.randomUUID(), null, OffsetDateTime.now().plusDays(1));

    @Mock
    UserRoleRepository repository;

    @Spy
    UserRoleMapper mapper = Mappers.getMapper(UserRoleMapper.class);

    @Mock
    IFindRoleByIdUseCase findRoleById;

    @Mock
    IFindRoleNamesByUserIdUseCase findRoleNames;

    @InjectMocks
    CreateUserRoleUseCase useCase;

    @Captor
    ArgumentCaptor<UserRoleEntity> assignment;

    private void givenRole(String name, boolean active) {
        RoleEntity role = new RoleEntity();
        role.setId(DTO.getRoleId());
        role.setName(name);
        role.setIsActive(active);
        when(findRoleById.execute(DTO.getRoleId())).thenReturn(Result.ok(role));
    }

    @Test
    @DisplayName("assigns the role and records who did it")
    void assigns() {
        givenRole("Support", true);
        when(repository.insert(any())).thenAnswer(call -> call.getArgument(0));

        Result<UserRoleEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(201);
        InOrder order = inOrder(findRoleById, repository);
        order.verify(findRoleById).execute(DTO.getRoleId());
        order.verify(repository).insert(assignment.capture());
        assertThat(assignment.getValue())
                .returns(DTO.getUserId(), UserRoleEntity::getUserId)
                .returns(DTO.getRoleId(), UserRoleEntity::getRoleId)
                .returns(DTO.getExpiresAt(), UserRoleEntity::getExpiresAt)
                .returns(OPERATOR, UserRoleEntity::getAssignedById);
    }

    @Test
    @DisplayName("lets only MASTER assign the administrator role")
    void administratorRole() {
        givenRole("ADMINISTRADOR", true);
        when(findRoleNames.execute(OPERATOR)).thenReturn(Result.ok(List.of("ADMINISTRADOR")));

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(403);
        verifyNoInteractions(repository);

        when(findRoleNames.execute(OPERATOR)).thenReturn(Result.ok(List.of("MASTER")));
        when(repository.insert(any())).thenAnswer(call -> call.getArgument(0));

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(201);
    }

    @Test
    @DisplayName("never assigns the MASTER role")
    void masterRole() {
        givenRole("MASTER", true);

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(403);
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("refuses an operator who assigns a role to themselves")
    void selfAssignment() {
        assertThat(useCase.execute(DTO, DTO.getUserId()).getStatus()).isEqualTo(403);
        verifyNoInteractions(findRoleById, repository);
    }

    @Test
    @DisplayName("refuses an inactive role")
    void inactiveRole() {
        givenRole("Support", false);

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(400);
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("repeats the answer of the role lookup when there is no such role")
    void unknownRole() {
        when(findRoleById.execute(DTO.getRoleId())).thenReturn(Result.notFound("Role not found"));

        Result<UserRoleEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).isEqualTo("Role not found");
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("names the user of the request when that user does not exist")
    void unknownUser() {
        givenRole("Support", true);
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.FOREIGN_KEY, "fk_user_roles_user"));

        Result<UserRoleEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getFirstError()).contains(DTO.getUserId().toString());
    }

    @Test
    @DisplayName("is a conflict when the user already has the role")
    void alreadyAssigned() {
        givenRole("Support", true);
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, "uk_user_roles_active"));

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(409);
    }
}
