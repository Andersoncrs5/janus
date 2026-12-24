package org.janus.modules.authorization.application.service.rolepermission;

import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UpdateRolePermissionUseCase")
class UpdateRolePermissionUseCaseTest {

    private static final UUID ID = UUID.randomUUID();

    @Mock
    RolePermissionRepository repository;

    @Spy
    RolePermissionMapper mapper = Mappers.getMapper(RolePermissionMapper.class);

    @InjectMocks
    UpdateRolePermissionUseCase useCase;

    @Test
    @DisplayName("locks the grant, changes only what was sent and saves it")
    void changesOnlyWhatWasSent() {
        OffsetDateTime expiresAt = OffsetDateTime.now().plusDays(3);
        RolePermissionEntity grant = RolePermissionEntity.builder()
                .id(ID).effect(PermissionEffectEnum.ALLOW).expiresAt(expiresAt).build();
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(grant));
        when(repository.save(grant)).thenReturn(grant);

        Result<RolePermissionEntity> result =
                useCase.execute(new UpdateRolePermissionDTO(PermissionEffectEnum.DENY, null, null), ID);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.getData())
                .returns(PermissionEffectEnum.DENY, RolePermissionEntity::getEffect)
                .returns(expiresAt, RolePermissionEntity::getExpiresAt);
        InOrder order = inOrder(repository);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).save(grant);
    }

    @Test
    @DisplayName("is not found when there is no such grant")
    void unknownGrant() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        Result<RolePermissionEntity> result =
                useCase.execute(new UpdateRolePermissionDTO(PermissionEffectEnum.DENY, null, null), ID);

        assertThat(result.getStatus()).isEqualTo(404);
        verify(repository, never()).save(any());
    }
}
