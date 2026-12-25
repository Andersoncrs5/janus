package org.janus.modules.access.application.service;

import org.janus.modules.access.application.dto.UserAccessDTO;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FindUserAccessUseCase")
class FindUserAccessUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final Grant GRANT = new Grant("support", "orders:read", PermissionEffectEnum.ALLOW, null);

    @Mock
    IFindUserByIdUseCase findUser;

    @Mock
    IResolveUserAccessUseCase resolveAccess;

    @InjectMocks
    FindUserAccessUseCase useCase;

    private static Result<UserEntity> user(boolean active) {
        return Result.ok(UserEntity.builder().id(USER).isActive(active).build());
    }

    @Test
    @DisplayName("tells what a user may do now, and where each permission comes from")
    void finds() {
        when(findUser.execute(USER)).thenReturn(user(true));
        when(resolveAccess.execute(USER)).thenReturn(new UserAccess(Set.of("support"), List.of(GRANT)));

        assertThat(useCase.execute(USER).getData()).isEqualTo(new UserAccessDTO(
                USER, true, new TreeSet<>(Set.of("support")), new TreeSet<>(Set.of("orders:read")), List.of(GRANT)));

        InOrder order = inOrder(findUser, resolveAccess);
        order.verify(findUser).execute(USER);
        order.verify(resolveAccess).execute(USER);
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("lets a user who is not active do nothing, whatever the roles")
    void inactive() {
        when(findUser.execute(USER)).thenReturn(user(false));

        assertThat(useCase.execute(USER).getData())
                .returns(false, UserAccessDTO::isActive)
                .returns(new TreeSet<>(), UserAccessDTO::roles)
                .returns(new TreeSet<>(), UserAccessDTO::permissions);
        verifyNoInteractions(resolveAccess);
    }

    @Test
    @DisplayName("knows nothing about somebody who is no user")
    void unknown() {
        when(findUser.execute(USER)).thenReturn(Result.notFound("User not found"));

        assertThat(useCase.execute(USER)).returns(404, Result::getStatus).returns("User not found", Result::getError);
        verifyNoInteractions(resolveAccess);
    }
}
