package org.janus.modules.authorization.application.service.permission;

import org.janus.modules.authorization.port.out.PermissionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FindActivePermissionsUseCase")
class FindActivePermissionsUseCaseTest {

    @Mock
    PermissionRepository repository;

    @InjectMocks
    FindActivePermissionsUseCase useCase;

    @Test
    @DisplayName("tells which of the slugs are permissions")
    void finds() {
        when(repository.findActiveSlugs(Set.of("users:read", "nothing"))).thenReturn(Set.of("users:read"));

        assertThat(useCase.execute(Set.of("users:read", "nothing"))).containsExactly("users:read");
    }

    @Test
    @DisplayName("does not look for nothing")
    void none() {
        assertThat(useCase.execute(Set.of())).isEmpty();

        verifyNoInteractions(repository);
    }
}
