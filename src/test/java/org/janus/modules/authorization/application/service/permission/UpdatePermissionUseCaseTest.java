package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.event.PermissionChanged;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.support.Snapshots;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("UpdatePermissionUseCase")
class UpdatePermissionUseCaseTest {

    private static final UUID ID = UUID.randomUUID();
    private static final UpdatePermissionDTO DTO = new UpdatePermissionDTO(
            "Read all reports", null, null, null, null, null, PermissionRiskLevel.HIGH, false, null);

    @Mock
    PermissionRepository repository;

    @Spy
    PermissionMapper mapper = Mappers.getMapper(PermissionMapper.class);

    @Spy
    ChangeFinder changes = Snapshots.changeFinder();

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    UpdatePermissionUseCase useCase;

    private static PermissionEntity permission() {
        PermissionEntity permission = new PermissionEntity();
        permission.setId(ID);
        permission.setName("Read reports");
        permission.setSlug("reports:read");
        permission.setRiskLevel(PermissionRiskLevel.LOW);
        permission.setIsActive(true);
        permission.setIsSystem(false);
        return permission;
    }

    @Test
    @DisplayName("locks the permission, changes only what was sent, saves it and tells the others")
    void changesOnlyWhatWasSent() {
        PermissionEntity permission = permission();
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(permission));
        when(repository.save(permission)).thenReturn(permission);

        Result<PermissionEntity> result = useCase.execute(DTO, ID);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.getData())
                .returns("Read all reports", PermissionEntity::getName)
                .returns(PermissionRiskLevel.HIGH, PermissionEntity::getRiskLevel)
                .returns(false, PermissionEntity::getIsActive)
                .returns("reports:read", PermissionEntity::getSlug);
        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).save(permission);
        order.verify(events).fire(new PermissionChanged(ID, Change.UPDATED, List.of(
                new FieldChange("name", "Read reports", "Read all reports"),
                new FieldChange("riskLevel", "LOW", "HIGH"),
                new FieldChange("isActive", true, false))));
    }

    @Test
    @DisplayName("refuses a permission of the system")
    void systemPermission() {
        PermissionEntity permission = permission();
        permission.setIsSystem(true);
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(permission));

        Result<PermissionEntity> result = useCase.execute(DTO, ID);

        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getError()).isEqualTo("System permissions cannot be changed");
        assertThat(permission.getName()).isEqualTo("Read reports");
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("is not found when there is no such permission")
    void unknownPermission() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        assertThat(useCase.execute(DTO, ID).getStatus()).isEqualTo(404);
        verify(repository, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"uk_permissions_slug_active", "uk_permissions_name_active"})
    @DisplayName("is a conflict when the new name or slug is taken")
    void rejectsTakenValues(String constraint) {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(permission()));
        when(repository.save(any())).thenThrow(
                violationOf(DataIntegrityViolationException.Kind.UNIQUE, constraint));

        Result<PermissionEntity> result = useCase.execute(DTO, ID);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getError()).startsWith("Permission already exists with this");
    }
}
