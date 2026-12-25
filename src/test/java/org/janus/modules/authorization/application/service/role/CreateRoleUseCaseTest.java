package org.janus.modules.authorization.application.service.role;

import jakarta.enterprise.event.Event;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.RoleChanged;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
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
import static org.janus.shared.domain.exception.DataIntegrityViolationException.Kind.UNIQUE;
import static org.janus.support.Violations.violationOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CreateRoleUseCase")
class CreateRoleUseCaseTest {

    private static final CreateRoleDTO DTO = new CreateRoleDTO("Support", "Answers tickets", "support");

    @Mock
    RoleRepository repository;

    @Spy
    RoleMapper mapper = Mappers.getMapper(RoleMapper.class);

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    CreateRoleUseCase useCase;

    @Captor
    ArgumentCaptor<RoleEntity> role;

    @Test
    @DisplayName("creates an active role that is not a system role, and tells the others")
    void createsRole() {
        RoleEntity stored = RoleEntity.builder().id(UUID.randomUUID()).build();
        when(repository.insert(any())).thenReturn(stored);

        Result<RoleEntity> result = useCase.execute(DTO);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isSameAs(stored);
        InOrder order = inOrder(repository, events);
        order.verify(repository).insert(role.capture());
        order.verify(events).fire(new RoleChanged(stored.getId(), Change.CREATED));
        assertThat(role.getValue().getName()).isEqualTo("Support");
        assertThat(role.getValue().getDescription()).isEqualTo("Answers tickets");
        assertThat(role.getValue().getSlug()).isEqualTo("support");
        assertThat(role.getValue().getIsActive()).isTrue();
        assertThat(role.getValue().getIsSystem()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            "uk_roles_slug_active, Role already exists with this slug",
            "uk_roles_name_active, Role already exists with this name",
    })
    @DisplayName("is a conflict when the name or the slug is taken")
    void rejectsTakenValues(String constraint, String message) {
        when(repository.insert(any())).thenThrow(violationOf(UNIQUE, constraint));

        Result<RoleEntity> result = useCase.execute(DTO);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getError()).isEqualTo(message);
        verifyNoInteractions(events);
    }
}
