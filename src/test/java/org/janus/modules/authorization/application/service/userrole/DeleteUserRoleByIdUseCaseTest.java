package org.janus.modules.authorization.application.service.userrole;

import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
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
@DisplayName("DeleteUserRoleByIdUseCase")
class DeleteUserRoleByIdUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UUID OPERATOR = UUID.randomUUID();
    private static final RoleEntity ROLE = RoleEntity.builder().id(UUID.randomUUID()).slug("support").build();

    @Mock
    UserRoleRepository repository;

    @Mock
    RoleRepository roleRepository;

    @Mock
    PrivilegeGuard privilegeGuard;

    @InjectMocks
    DeleteUserRoleByIdUseCase useCase;

    private void givenAssignment() {
        when(repository.findById(ID)).thenReturn(Optional.of(UserRoleEntity.builder().roleId(ROLE.getId()).build()));
        when(roleRepository.findByIdWithDeleted(ROLE.getId())).thenReturn(Optional.of(ROLE));
    }

    @Test
    @DisplayName("checks the operator and then revokes the role, even one that was deleted")
    void revokes() {
        givenAssignment();
        when(privilegeGuard.checkRevocation(ROLE, OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.execute(ID, OPERATOR).getStatus()).isEqualTo(200);

        InOrder order = inOrder(privilegeGuard, repository);
        order.verify(privilegeGuard).checkRevocation(ROLE, OPERATOR);
        order.verify(repository).deleteById(ID);
    }

    @Test
    @DisplayName("revokes nothing when the guard refuses")
    void refused() {
        givenAssignment();
        when(privilegeGuard.checkRevocation(ROLE, OPERATOR)).thenReturn(Result.forbidden("Not you"));

        assertThat(useCase.execute(ID, OPERATOR).getStatus()).isEqualTo(403);
        verify(repository, never()).deleteById(any());
    }

    @Test
    @DisplayName("is not found when there is no such assignment")
    void unknownAssignment() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThat(useCase.execute(ID, OPERATOR).getStatus()).isEqualTo(404);
        verifyNoInteractions(roleRepository, privilegeGuard);
    }
}
