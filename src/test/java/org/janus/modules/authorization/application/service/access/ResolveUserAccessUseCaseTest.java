package org.janus.modules.authorization.application.service.access;

import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ResolveUserAccessUseCase")
class ResolveUserAccessUseCaseTest {

    @Mock
    AccessRepository repository;

    @InjectMocks
    ResolveUserAccessUseCase useCase;

    @Test
    @DisplayName("puts the roles of the user and their grants together")
    void resolves() {
        UUID userId = UUID.randomUUID();
        List<Grant> grants = List.of(new Grant("support", "users:read", PermissionEffectEnum.ALLOW, null));
        when(repository.findRoles(userId)).thenReturn(Set.of("support", "empty"));
        when(repository.findGrants(userId)).thenReturn(grants);

        UserAccess access = useCase.execute(userId);

        assertThat(access).isEqualTo(new UserAccess(Set.of("support", "empty"), grants));
    }

    @Test
    @DisplayName("leaves out what comes from the groups of another system")
    void withoutProvisionedGroups() {
        UUID userId = UUID.randomUUID();
        List<Grant> grants = List.of(new Grant("support", "users:read", PermissionEffectEnum.ALLOW, null));
        when(repository.findOwnRoles(userId)).thenReturn(Set.of("support")).thenReturn(Set.of());
        when(repository.findOwnGrants(userId)).thenReturn(grants);

        assertThat(useCase.withoutProvisionedGroups(userId)).isEqualTo(new UserAccess(Set.of("support"), grants));
        assertThat(useCase.withoutProvisionedGroups(userId)).isEqualTo(UserAccess.NONE);

        verify(repository, never()).findRoles(any());
        verify(repository, never()).findGrants(any());
    }

    @Test
    @DisplayName("does not look for grants when the user has no role")
    void withoutRoles() {
        when(repository.findRoles(any())).thenReturn(Set.of());

        assertThat(useCase.execute(UUID.randomUUID())).isEqualTo(UserAccess.NONE);
        verify(repository, never()).findGrants(any());
    }
}
