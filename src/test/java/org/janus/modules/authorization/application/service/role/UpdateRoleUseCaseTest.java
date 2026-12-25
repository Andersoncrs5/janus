package org.janus.modules.authorization.application.service.role;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.RoleChanged;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.support.Snapshots;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import static org.janus.shared.domain.exception.DataIntegrityViolationException.Kind.UNIQUE;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("UpdateRoleUseCase")
class UpdateRoleUseCaseTest {

    private static final UUID ID = UUID.randomUUID();

    @Mock
    RoleRepository repository;

    @Spy
    RoleMapper mapper = Mappers.getMapper(RoleMapper.class);

    @Spy
    ChangeFinder changes = Snapshots.changeFinder();

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    UpdateRoleUseCase useCase;

    private static RoleEntity supportRole() {
        RoleEntity role = new RoleEntity();
        role.setId(ID);
        role.setName("Support");
        role.setSlug("support");
        role.setDescription("Answers tickets");
        role.setIsActive(true);
        role.setIsSystem(false);
        return role;
    }

    @Test
    @DisplayName("locks the role, changes only what was sent, saves it and tells the others")
    void changesOnlyWhatWasSent() {
        RoleEntity role = supportRole();
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(role));
        when(repository.save(role)).thenReturn(role);

        Result<RoleEntity> result = useCase.execute(ID, new UpdateRoleDTO("Help desk", null, false, null));

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(role.getName()).isEqualTo("Help desk");
        assertThat(role.getIsActive()).isFalse();
        assertThat(role.getSlug()).isEqualTo("support");
        assertThat(role.getDescription()).isEqualTo("Answers tickets");
        InOrder order = inOrder(repository, events);
        order.verify(repository).findByIdForUpdate(ID);
        order.verify(repository).save(role);
        order.verify(events).fire(new RoleChanged(ID, Change.UPDATED, List.of(
                new FieldChange("name", "Support", "Help desk"),
                new FieldChange("isActive", true, false))));
    }

    @Test
    @DisplayName("tells nobody when everything stays as it was")
    void withoutChanges() {
        RoleEntity role = supportRole();
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(role));
        when(repository.save(role)).thenReturn(role);

        Result<RoleEntity> result = useCase.execute(ID, new UpdateRoleDTO("Support", null, true, null));

        assertThat(result.getStatus()).isEqualTo(200);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("refuses a role of the system")
    void systemRole() {
        RoleEntity role = supportRole();
        role.setIsSystem(true);
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(role));

        Result<RoleEntity> result = useCase.execute(ID, new UpdateRoleDTO("Help desk", null, null, null));

        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getError()).isEqualTo("System roles cannot be changed");
        assertThat(role.getName()).isEqualTo("Support");
        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("is not found when there is no such role")
    void unknownRole() {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.empty());

        Result<RoleEntity> result = useCase.execute(ID, new UpdateRoleDTO("Help desk", null, null, null));

        assertThat(result.getStatus()).isEqualTo(404);
        verify(repository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({
            "uk_roles_slug_active, Role already exists with this slug",
            "uk_roles_name_active, Role already exists with this name",
    })
    @DisplayName("is a conflict when the new name or slug is taken")
    void rejectsTakenValues(String constraint, String message) {
        when(repository.findByIdForUpdate(ID)).thenReturn(Optional.of(supportRole()));
        when(repository.save(any())).thenThrow(violationOf(UNIQUE, constraint));

        Result<RoleEntity> result = useCase.execute(ID, new UpdateRoleDTO("Taken", null, null, "taken"));

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getError()).isEqualTo(message);
    }
}
