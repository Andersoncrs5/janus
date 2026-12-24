package org.janus.modules.authorization.application.service.userrole;

import org.janus.modules.authorization.port.in.userrole.IFindRoleNameByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindRoleNamesByUserIdUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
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

    @Mock
    UserRoleRepository repository;

    @Mock
    IFindRoleNameByIdUseCase findRoleNameById;

    @Mock
    IFindRoleNamesByUserIdUseCase findRoleNames;

    @InjectMocks
    DeleteUserRoleByIdUseCase useCase;

    @Test
    @DisplayName("revokes a common role after looking it up")
    void revokes() {
        when(findRoleNameById.execute(ID)).thenReturn(Result.ok("Support"));
        when(repository.deleteById(ID)).thenReturn(1);

        assertThat(useCase.execute(ID, OPERATOR).isSuccess()).isTrue();
        InOrder order = inOrder(findRoleNameById, repository);
        order.verify(findRoleNameById).execute(ID);
        order.verify(repository).deleteById(ID);
    }

    @Test
    @DisplayName("lets only MASTER revoke the administrator role")
    void administratorRole() {
        when(findRoleNameById.execute(ID)).thenReturn(Result.ok("ADMINISTRADOR"));
        when(findRoleNames.execute(OPERATOR)).thenReturn(Result.ok(List.of("ADMINISTRADOR")));

        assertThat(useCase.execute(ID, OPERATOR).getStatus()).isEqualTo(403);
        verify(repository, never()).deleteById(any());

        when(findRoleNames.execute(OPERATOR)).thenReturn(Result.ok(List.of("MASTER")));
        when(repository.deleteById(ID)).thenReturn(1);

        assertThat(useCase.execute(ID, OPERATOR).isSuccess()).isTrue();
    }

    @Test
    @DisplayName("never revokes the MASTER role")
    void masterRole() {
        when(findRoleNameById.execute(ID)).thenReturn(Result.ok("MASTER"));

        assertThat(useCase.execute(ID, OPERATOR).getStatus()).isEqualTo(403);
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("is not found when there is no such assignment")
    void unknownAssignment() {
        when(findRoleNameById.execute(ID)).thenReturn(Result.notFound("Role name not found"));

        assertThat(useCase.execute(ID, OPERATOR).getStatus()).isEqualTo(404);
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("is not found when someone else revoked it in the meantime")
    void alreadyRevoked() {
        when(findRoleNameById.execute(ID)).thenReturn(Result.ok("Support"));
        when(repository.deleteById(ID)).thenReturn(0);

        assertThat(useCase.execute(ID, OPERATOR).getStatus()).isEqualTo(404);
    }
}
