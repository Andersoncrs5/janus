package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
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
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.support.Snapshots;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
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
@Tag("unit")
@DisplayName("UpdateRolePermissionUseCase")
class UpdateRolePermissionUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UpdateRolePermissionDTO DTO =
            new UpdateRolePermissionDTO(PermissionEffectEnum.DENY, null, null);
    private static final RoleEntity ROLE = RoleEntity.builder().id(UUID.randomUUID()).build();
    private static final PermissionEntity PERMISSION = PermissionEntity.builder().id(UUID.randomUUID()).build();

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

    @Spy
    ChangeFinder changes = Snapshots.changeFinder();

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    UpdateRolePermissionUseCase useCase;

    private final RolePermissionEntity grant = RolePermissionEntity.builder()
            .id(ID).roleId(ROLE.getId()).permissionId(PERMISSION.getId())
            .effect(PermissionEffectEnum.ALLOW).expiresAt(OffsetDateTime.now().plusDays(3)).build();

    private void givenGrant() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(grant));
        when(roleRepository.findByIdWithDeleted(ROLE.getId())).thenReturn(Optional.of(ROLE));
        when(permissionRepository.findByIdWithDeleted(PERMISSION.getId())).thenReturn(Optional.of(PERMISSION));
    }

    @Test
    @DisplayName("locks the grant, checks the operator, changes only what was sent, saves it and tells the others")
    void changesOnlyWhatWasSent() {
        OffsetDateTime expiresAt = grant.getExpiresAt();
        givenGrant();
        when(privilegeGuard.checkGrant(ROLE, PERMISSION, OPERATOR)).thenReturn(Result.ok());
        when(repository.save(grant)).thenReturn(grant);

        Result<RolePermissionEntity> result = useCase.execute(DTO, ID, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.getData())
                .returns(PermissionEffectEnum.DENY, RolePermissionEntity::getEffect)
                .returns(expiresAt, RolePermissionEntity::getExpiresAt);
        InOrder order = inOrder(repository, privilegeGuard, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(privilegeGuard).checkGrant(ROLE, PERMISSION, OPERATOR);
        order.verify(repository).save(grant);
        order.verify(events).fire(new RolePermissionChanged(ROLE.getId(), PERMISSION.getId(), Change.UPDATED,
                List.of(new FieldChange("effect", "ALLOW", "DENY"))));
    }

    @Test
    @DisplayName("changes nothing when the guard refuses")
    void refused() {
        givenGrant();
        when(privilegeGuard.checkGrant(ROLE, PERMISSION, OPERATOR)).thenReturn(Result.forbidden("Not you"));

        assertThat(useCase.execute(DTO, ID, OPERATOR).getStatus()).isEqualTo(403);
        assertThat(grant.getEffect()).isEqualTo(PermissionEffectEnum.ALLOW);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("is not found when there is no such grant")
    void unknownGrant() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        assertThat(useCase.execute(DTO, ID, OPERATOR).getStatus()).isEqualTo(404);
        verifyNoInteractions(privilegeGuard);
        verify(repository, never()).save(any());
    }
}
