package org.janus.modules.authorization.application.service.role;

import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExistsRoleByNameUseCaseTest {

    @Mock
    private RoleRepository repository;

    @InjectMocks
    private ExistsRoleByNameUseCase useCase;

    @Test

    @DisplayName("Deve retornar Result.success com valor true quando a role existir")
    void shouldReturnTrueWhenRoleExists() {
        String roleName = "ROLE_ADMIN";
        when(repository.existsByName(roleName)).thenReturn(true);

        Result<Boolean> result = useCase.execute(roleName);

        assertThat(result).isNotNull();
        assertThat(result.getData()).isEqualTo(true);
        verify(repository, times(1)).existsByName(roleName);
    }

    @Test
    @DisplayName("Deve retornar Result.success com valor false quando a role não existir")
    void shouldReturnFalseWhenRoleDoesNotExist() {
        String roleName = "ROLE_USER";
        when(repository.existsByName(roleName)).thenReturn(false);

        Result<Boolean> result = useCase.execute(roleName);

        assertThat(result).isNotNull();
        assertThat(result.getData()).isEqualTo(false);
        verify(repository, times(1)).existsByName(roleName);
    }
}
