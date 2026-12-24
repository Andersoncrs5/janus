package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.event.PermissionChanged;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.enums.permission.PermissionModule;
import org.janus.shared.domain.enums.permission.PermissionResource;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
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

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CreatePermissionUseCase")
class CreatePermissionUseCaseTest {

    private static final UUID OPERATOR = UUID.randomUUID();
    private static final CreatePermissionDTO DTO = new CreatePermissionDTO("Read reports", "reports:read",
            "Reads reports", PermissionModule.AUDIT, PermissionResource.USER, "read", null, null, null);

    @Mock
    PermissionRepository repository;

    @Spy
    PermissionMapper mapper = Mappers.getMapper(PermissionMapper.class);

    @Mock
    RoleRepository roleRepository;

    @Mock
    RolePermissionRepository rolePermissionRepository;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    CreatePermissionUseCase useCase;

    @Captor
    ArgumentCaptor<PermissionEntity> permission;

    @Captor
    ArgumentCaptor<RolePermissionEntity> grant;

    private UUID givenStored() {
        UUID id = UUID.randomUUID();
        when(repository.insert(any())).thenAnswer(call -> {
            PermissionEntity stored = call.getArgument(0);
            stored.setId(id);
            return stored;
        });
        return id;
    }

    @Test
    @DisplayName("creates the permission, grants it to the master role and tells the others")
    void createsAndGrants() {
        UUID id = givenStored();
        UUID masterId = UUID.randomUUID();
        when(roleRepository.findBySlug("master"))
                .thenReturn(Optional.of(RoleEntity.builder().id(masterId).build()));

        Result<PermissionEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(201);
        InOrder order = inOrder(repository, rolePermissionRepository, events);
        order.verify(repository).insert(permission.capture());
        order.verify(rolePermissionRepository).insert(grant.capture());
        order.verify(events).fire(new PermissionChanged(id, Change.CREATED));
        assertThat(permission.getValue())
                .returns("reports:read", PermissionEntity::getSlug)
                .returns("Read reports", PermissionEntity::getName)
                .returns(OPERATOR, PermissionEntity::getCreatedBy)
                .returns(true, PermissionEntity::getIsActive)
                .returns(false, PermissionEntity::getIsSystem)
                .returns(PermissionRiskLevel.LOW, PermissionEntity::getRiskLevel);
        assertThat(grant.getValue())
                .returns(masterId, RolePermissionEntity::getRoleId)
                .returns(id, RolePermissionEntity::getPermissionId)
                .returns(PermissionEffectEnum.ALLOW, RolePermissionEntity::getEffect)
                .returns(OPERATOR, RolePermissionEntity::getAssignedBy);
    }

    @ParameterizedTest
    @CsvSource({
            "UNIQUE, uk_permissions_slug_active, 409, Permission already exists with this slug",
            "UNIQUE, uk_permissions_name_active, 409, Permission already exists with this name",
            "UNIQUE, uk_permissions_module_resource_action_active, 409, 'Permission already exists for this module, resource, and action combination'",
            "CHECK, ck_permissions_metadata_is_object, 400, Metadata must be a JSON object",
    })
    @DisplayName("explains the violated constraint and grants nothing")
    void explainsViolations(DataIntegrityViolationException.Kind kind, String constraint, int status, String message) {
        when(repository.insert(any())).thenThrow(violationOf(kind, constraint));

        Result<PermissionEntity> result = useCase.execute(DTO, OPERATOR);

        assertThat(result.getStatus()).isEqualTo(status);
        assertThat(result.getError()).isEqualTo(message);
        verifyNoInteractions(rolePermissionRepository);
    }

    @Test
    @DisplayName("fails, which undoes the permission, when there is no master role")
    void withoutMaster() {
        givenStored();
        when(roleRepository.findBySlug("master")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(DTO, OPERATOR)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(rolePermissionRepository);
    }
}
