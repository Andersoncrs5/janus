package org.janus.modules.authorization.application.service.rolepermission;

import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreateRolePermissionUseCase")
class CreateRolePermissionUseCaseTest {

    private static final UUID OPERATOR = UUID.randomUUID();
    private static final CreateRolePermissionDTO DTO = new CreateRolePermissionDTO(
            UUID.randomUUID(), UUID.randomUUID(), PermissionEffectEnum.DENY, null, OffsetDateTime.now().plusDays(1));

    @Mock
    RolePermissionRepository repository;

    @Spy
    RolePermissionMapper mapper = Mappers.getMapper(RolePermissionMapper.class);

    @InjectMocks
    CreateRolePermissionUseCase useCase;

    @Captor
    ArgumentCaptor<RolePermissionEntity> grant;

    @Test
    @DisplayName("grants the permission and records who did it")
    void grants() {
        RolePermissionEntity stored = new RolePermissionEntity();
        when(repository.insert(any())).thenReturn(stored);

        Result<RolePermissionEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isSameAs(stored);
        verify(repository).insert(grant.capture());
        assertThat(grant.getValue())
                .returns(DTO.roleId(), RolePermissionEntity::getRoleId)
                .returns(DTO.permissionId(), RolePermissionEntity::getPermissionId)
                .returns(PermissionEffectEnum.DENY, RolePermissionEntity::getEffect)
                .returns(DTO.expiresAt(), RolePermissionEntity::getExpiresAt)
                .returns(OPERATOR, RolePermissionEntity::getAssignedBy);
    }

    @ParameterizedTest
    @CsvSource({
            "UNIQUE, uk_role_permissions_active, 409, Permission is already assigned to this role",
            "FOREIGN_KEY, fk_role_permissions_role, 404, Role not found with ID",
            "FOREIGN_KEY, fk_role_permissions_permission, 404, Permission not found with ID",
    })
    @DisplayName("explains the violated constraint")
    void translatesViolations(DataIntegrityViolationException.Kind kind, String constraint, int status, String message) {
        when(repository.insert(any())).thenThrow(violationOf(kind, constraint));

        Result<RolePermissionEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(status);
        assertThat(result.getFirstError()).startsWith(message);
    }
}
