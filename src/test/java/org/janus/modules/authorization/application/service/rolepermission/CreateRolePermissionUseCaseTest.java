package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.event.RolePermissionChanged;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CreateRolePermissionUseCase")
class CreateRolePermissionUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final CreateRolePermissionDTO DTO = new CreateRolePermissionDTO(
            UUID.randomUUID(), UUID.randomUUID(), PermissionEffectEnum.DENY, null, OffsetDateTime.now().plusDays(1));
    private static final RoleEntity ROLE = RoleEntity.builder().id(DTO.roleId()).build();
    private static final PermissionEntity PERMISSION = PermissionEntity.builder().id(DTO.permissionId()).build();

    @Mock
    RolePermissionRepository repository;

    @Spy
    RolePermissionMapper mapper = Mappers.getMapper(RolePermissionMapper.class);

    @Mock
    RoleRepository roleRepository;

    @Mock
    PermissionRepository permissionRepository;

    @Mock
    PrivilegeGuard privilegeGuard;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    CreateRolePermissionUseCase useCase;

    @Captor
    ArgumentCaptor<RolePermissionEntity> grant;

    @BeforeEach
    void setUp() {
        lenient().when(roleRepository.findById(DTO.roleId())).thenReturn(Optional.of(ROLE));
        lenient().when(permissionRepository.findById(DTO.permissionId())).thenReturn(Optional.of(PERMISSION));
        lenient().when(privilegeGuard.checkGrant(ROLE, PERMISSION, OPERATOR)).thenReturn(Result.ok());
    }

    @Test
    @DisplayName("checks the operator, grants the permission, records who did it and tells the others")
    void grants() {
        RolePermissionEntity stored = new RolePermissionEntity();
        when(repository.insert(any())).thenReturn(stored);

        Result<RolePermissionEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isSameAs(stored);
        InOrder order = inOrder(privilegeGuard, repository, events);
        order.verify(privilegeGuard).checkGrant(ROLE, PERMISSION, OPERATOR);
        order.verify(repository).insert(grant.capture());
        order.verify(events).fire(new RolePermissionChanged(DTO.roleId(), DTO.permissionId(), Change.CREATED));
        assertThat(grant.getValue())
                .returns(DTO.roleId(), RolePermissionEntity::getRoleId)
                .returns(DTO.permissionId(), RolePermissionEntity::getPermissionId)
                .returns(PermissionEffectEnum.DENY, RolePermissionEntity::getEffect)
                .returns(DTO.expiresAt(), RolePermissionEntity::getExpiresAt)
                .returns(OPERATOR.userId(), RolePermissionEntity::getAssignedBy);
    }

    @Test
    @DisplayName("grants nothing when the guard refuses")
    void refused() {
        when(privilegeGuard.checkGrant(ROLE, PERMISSION, OPERATOR)).thenReturn(Result.forbidden("Not you"));

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(403);
        verifyNoInteractions(repository, events);
    }

    @Test
    @DisplayName("says which of the two records does not exist")
    void unknownRecords() {
        when(permissionRepository.findById(DTO.permissionId())).thenReturn(Optional.empty());
        assertThat(useCase.execute(DTO, OPERATOR).getError())
                .isEqualTo("Permission not found with ID: " + DTO.permissionId());

        when(roleRepository.findById(DTO.roleId())).thenReturn(Optional.empty());
        Result<RolePermissionEntity> result = useCase.execute(DTO, OPERATOR);
        assertThat(result.getStatus()).isEqualTo(404);
        assertThat(result.getError()).isEqualTo("Role not found with ID: " + DTO.roleId());
        verifyNoInteractions(privilegeGuard, repository);
    }

    @Test
    @DisplayName("is a conflict when the role already has the permission")
    void alreadyGranted() {
        when(repository.insert(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, "uk_role_permissions_active"));

        assertThat(useCase.execute(DTO, OPERATOR).getStatus()).isEqualTo(409);
    }
}
