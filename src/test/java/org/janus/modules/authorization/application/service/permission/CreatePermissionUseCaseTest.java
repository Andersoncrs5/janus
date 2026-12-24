package org.janus.modules.authorization.application.service.permission;

import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.role.IFindRoleByNameUseCase;
import org.janus.modules.authorization.port.in.rolepermission.ICreateRolePermissionUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.enums.permission.PermissionModule;
import org.janus.shared.domain.enums.permission.PermissionResource;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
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
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreatePermissionUseCase")
class CreatePermissionUseCaseTest {

    private static final UUID OPERATOR = UUID.randomUUID();
    private static final CreatePermissionDTO DTO = new CreatePermissionDTO("Read reports", "reports:read",
            "Reads reports", PermissionModule.AUDIT, PermissionResource.USER, "read", null, null, null, null);

    @Mock
    IFindRoleByNameUseCase findRoleByName;

    @Mock
    ICreateRolePermissionUseCase createRolePermission;

    @Mock
    PermissionRepository repository;

    @Spy
    PermissionMapper mapper = Mappers.getMapper(PermissionMapper.class);

    @InjectMocks
    CreatePermissionUseCase useCase;

    @Captor
    ArgumentCaptor<PermissionEntity> permission;

    @Captor
    ArgumentCaptor<CreateRolePermissionDTO> grant;

    private final RoleEntity master = role();

    private static RoleEntity role() {
        RoleEntity role = new RoleEntity();
        role.setId(UUID.randomUUID());
        return role;
    }

    @Test
    @DisplayName("creates the permission and then grants it to MASTER")
    void createsAndGrants() {
        UUID id = UUID.randomUUID();
        when(repository.insert(any())).thenAnswer(call -> {
            PermissionEntity stored = call.getArgument(0);
            stored.setId(id);
            return stored;
        });
        when(findRoleByName.execute("MASTER")).thenReturn(Result.ok(master));
        when(createRolePermission.execute(any(), any())).thenReturn(Result.created(new RolePermissionEntity()));

        Result<PermissionEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(201);
        InOrder order = inOrder(repository, createRolePermission);
        order.verify(repository).insert(permission.capture());
        order.verify(createRolePermission).execute(grant.capture(), eq(OPERATOR));
        assertThat(permission.getValue())
                .returns("reports:read", PermissionEntity::getSlug)
                .returns("Read reports", PermissionEntity::getName)
                .returns(OPERATOR, PermissionEntity::getCreatedBy)
                .returns(true, PermissionEntity::getIsActive)
                .returns(false, PermissionEntity::getIsSystem)
                .returns(PermissionRiskLevel.LOW, PermissionEntity::getRiskLevel);
        assertThat(grant.getValue()).isEqualTo(
                new CreateRolePermissionDTO(master.getId(), id, PermissionEffectEnum.ALLOW, null, null));
    }

    @ParameterizedTest
    @CsvSource({
            "UNIQUE, uk_permissions_slug_active, 409, Permission already exists with this slug",
            "UNIQUE, uk_permissions_name_active, 409, Permission already exists with this name",
            "UNIQUE, uk_permissions_module_resource_action_active, 409, 'Permission already exists for this module, resource, and action combination'",
            "CHECK, ck_permissions_metadata_is_object, 400, Metadata must be a JSON object",
    })
    @DisplayName("explains the violated constraint and grants nothing")
    void translatesViolations(DataIntegrityViolationException.Kind kind, String constraint, int status, String message) {
        when(repository.insert(any())).thenThrow(violationOf(kind, constraint));

        Result<PermissionEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(status);
        assertThat(result.getFirstError()).isEqualTo(message);
        verifyNoInteractions(findRoleByName, createRolePermission);
    }

    @Test
    @DisplayName("fails as a whole when the permission cannot be granted to MASTER")
    void failsWhenGrantFails() {
        when(repository.insert(any())).thenAnswer(call -> call.getArgument(0));
        when(findRoleByName.execute("MASTER")).thenReturn(Result.ok(master));
        when(createRolePermission.execute(any(), any())).thenReturn(Result.conflict("Already granted"));

        assertThatThrownBy(() -> useCase.execute(DTO, OPERATOR))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Already granted");
    }

    @Test
    @DisplayName("fails as a whole when there is no MASTER role")
    void failsWithoutMaster() {
        when(repository.insert(any())).thenAnswer(call -> call.getArgument(0));
        when(findRoleByName.execute("MASTER")).thenReturn(Result.notFound("Role not found"));

        assertThatThrownBy(() -> useCase.execute(DTO, OPERATOR)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(createRolePermission);
    }
}
