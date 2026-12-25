package org.janus.modules.authorization.application.service.permission;

import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FindActivePermissionsUseCase")
class FindActivePermissionsUseCaseTest {

    @Mock
    PermissionRepository repository;

    @InjectMocks
    FindActivePermissionsUseCase useCase;

    @Test
    @DisplayName("tells which of the slugs are permissions, and what they are for")
    void finds() {
        PermissionEntity permission = PermissionEntity.builder().slug("users:read").build();
        when(repository.findActive(Set.of("users:read", "nothing"))).thenReturn(List.of(permission));

        assertThat(useCase.execute(Set.of("users:read", "nothing"))).containsExactly("users:read");
        assertThat(useCase.find(Set.of("users:read", "nothing"))).containsExactly(permission);
    }

    @Test
    @DisplayName("does not look for nothing")
    void none() {
        assertThat(useCase.execute(Set.of())).isEmpty();
        assertThat(useCase.find(Set.of())).isEmpty();

        verifyNoInteractions(repository);
    }
}
