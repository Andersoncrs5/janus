package org.janus.modules.authorization.application.service.rolepermission;

import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Whether a role has a permission")
public class ExistsRolePermissionByRoleIdAndPermissionIdUseCaseTest {

    @Mock
    private RolePermissionRepository repository;

    @InjectMocks
    private ExistsRolePermissionByRoleIdAndPermissionIdUseCase useCase;

    private UUID roleId;
    private UUID permissionId;

    @BeforeEach
    void setUp() {
        roleId = UUID.randomUUID();
        permissionId = UUID.randomUUID();
    }

    @Nested
    @DisplayName("Validation Scenarios")
    class ValidationScenarios {
    }

    @Nested
    @DisplayName("Success Scenarios")
    class SuccessScenarios {

        @Test
        @DisplayName("Should return true when role permission exists")
        void shouldReturnTrueWhenRolePermissionExists() {
            when(repository.existsByRoleIdAndPermissionId(roleId, permissionId)).thenReturn(true);

            Result<Boolean> result = useCase.execute(roleId, permissionId);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData()).isTrue();

            verify(repository, times(1)).existsByRoleIdAndPermissionId(roleId, permissionId);
        }
    }

    @Nested
    @DisplayName("Unexpected Error Scenarios")
    class UnexpectedErrorScenarios {
    }

        @Test
        @DisplayName("Should return false when role permission does not exist")
        void shouldReturnFalseWhenRolePermissionDoesNotExist() {
            when(repository.existsByRoleIdAndPermissionId(roleId, permissionId)).thenReturn(false);

            Result<Boolean> result = useCase.execute(roleId, permissionId);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData()).isFalse();

            verify(repository, times(1)).existsByRoleIdAndPermissionId(roleId, permissionId);
        }
}
