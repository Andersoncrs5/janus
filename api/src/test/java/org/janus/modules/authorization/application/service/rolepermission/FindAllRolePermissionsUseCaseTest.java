package org.janus.modules.authorization.application.service.rolepermission;

import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.page.Page;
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

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Searching the permissions of the roles")
public class FindAllRolePermissionsUseCaseTest {

    @Mock
    private RolePermissionRepository repository;

    @InjectMocks
    private FindAllRolePermissionsUseCase useCase;

    private RolePermissionFilterDTO filterDTO;
    private RolePermissionEntity rolePermissionEntity;
    private Page<RolePermissionEntity> pageResult;

    @BeforeEach
    void setUp() {
        filterDTO = new RolePermissionFilterDTO();

        rolePermissionEntity = new RolePermissionEntity();
        rolePermissionEntity.setId(UUID.randomUUID());

        pageResult = new Page<>(List.of(rolePermissionEntity), 1L, 1, 10);
    }

    @Nested
    @DisplayName("Validation Scenarios")
    class ValidationScenarios {
    }

    @Nested
    @DisplayName("Success Scenarios")
    class SuccessScenarios {

        @Test
        @DisplayName("Should successfully find and return paginated role permissions")
        void shouldFindAllRolePermissionsSuccessfully() {
            when(repository.findAll(filterDTO)).thenReturn(pageResult);

            Result<Page<RolePermissionEntity>> result = useCase.execute(filterDTO);

            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getStatus()).isEqualTo(200);
            assertThat(result.getData()).isEqualTo(pageResult);

            verify(repository, times(1)).findAll(filterDTO);
        }
    }

    @Nested
    @DisplayName("Unexpected Error Scenarios")
    class UnexpectedErrorScenarios {
    }
}
