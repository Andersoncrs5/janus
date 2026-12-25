package org.janus.modules.authorization.application.service.access;

import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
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
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FindUsersWithPermissionUseCase")
class FindUsersWithPermissionUseCaseTest {

    private static final String PERMISSION = "doors:open";

    @Mock
    AccessRepository repository;
    @Mock
    IResolveUserAccessUseCase resolveAccess;
    @InjectMocks
    FindUsersWithPermissionUseCase useCase;

    private static UserAccess access(PermissionEffectEnum... effects) {
        return new UserAccess(Set.of("porter"), Stream.of(effects)
                .map(effect -> new Grant("porter", PERMISSION, effect, null)).toList());
    }

    @Test
    @DisplayName("finds who has the permission from a role, and leaves out whom another role denies it")
    void finds() {
        UUID allowed = UUID.randomUUID();
        UUID denied = UUID.randomUUID();
        when(repository.findUsersGranted(PERMISSION)).thenReturn(List.of(allowed, denied));
        when(resolveAccess.execute(allowed)).thenReturn(access(PermissionEffectEnum.ALLOW));
        when(resolveAccess.execute(denied)).thenReturn(access(PermissionEffectEnum.ALLOW, PermissionEffectEnum.DENY));

        assertThat(useCase.execute(PERMISSION)).containsExactly(allowed);
    }
}
