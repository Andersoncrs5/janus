package org.janus.modules.bootstrap.service;

import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.in.role.IFindRoleByNameUseCase;
import org.janus.modules.authorization.port.in.userrole.IExistsByUserIdAndRoleIdUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.shared.domain.exception.InternalServerErrorException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LinkRoleMasterToUserMasterUseCaseTest {

    private static final String EMAIL = "admin@gmail.com";

    @Mock
    private BootstrapProperties properties;
    @Mock
    private BootstrapProperties.MasterConfig masterConfig;
    @Mock
    private IFindUserByEmailUseCase findUserByEmail;
    @Mock
    private IFindRoleByNameUseCase findRoleByName;
    @Mock
    private IExistsByUserIdAndRoleIdUseCase existsByUserIdAndRoleId;
    @Mock
    private UserRoleRepository repository;

    @InjectMocks
    private LinkRoleMasterToUserMasterUseCase useCase;

    private UserEntity user;
    private RoleEntity role;

    @BeforeEach
    void setUp() {
        user = new UserEntity();
        user.setId(UUID.randomUUID());
        role = new RoleEntity();
        role.setId(UUID.randomUUID());

        when(properties.master()).thenReturn(masterConfig);
        when(masterConfig.email()).thenReturn(EMAIL);
    }

    @Test
    @DisplayName("Should link the MASTER role to the master user when the link does not exist")
    void shouldLinkRoleToUser() {
        when(findUserByEmail.execute(EMAIL)).thenReturn(Result.success(user));
        when(findRoleByName.execute("MASTER")).thenReturn(Result.success(role));
        when(existsByUserIdAndRoleId.execute(user.getId(), role.getId())).thenReturn(Result.success(false));

        useCase.execute();

        ArgumentCaptor<UserRoleEntity> captor = ArgumentCaptor.forClass(UserRoleEntity.class);
        InOrder order = inOrder(findUserByEmail, findRoleByName, existsByUserIdAndRoleId, repository);
        order.verify(findUserByEmail).execute(EMAIL);
        order.verify(findRoleByName).execute("MASTER");
        order.verify(existsByUserIdAndRoleId).execute(user.getId(), role.getId());
        order.verify(repository).insert(captor.capture());

        assertThat(captor.getValue())
                .returns(user.getId(), UserRoleEntity::getUserId)
                .returns(role.getId(), UserRoleEntity::getRoleId)
                .returns(null, UserRoleEntity::getAssignedById);
    }

    @Test
    @DisplayName("Should do nothing when the master user already has the role")
    void shouldSkipWhenAlreadyLinked() {
        when(findUserByEmail.execute(EMAIL)).thenReturn(Result.success(user));
        when(findRoleByName.execute("MASTER")).thenReturn(Result.success(role));
        when(existsByUserIdAndRoleId.execute(user.getId(), role.getId())).thenReturn(Result.success(true));

        useCase.execute();

        verify(repository, never()).insert(any());
    }

    @Test
    @DisplayName("Should fail when the master user does not exist")
    void shouldFailWhenUserIsMissing() {
        when(findUserByEmail.execute(EMAIL)).thenReturn(Result.notFound("User not found"));

        assertThatThrownBy(() -> useCase.execute())
                .isInstanceOf(InternalServerErrorException.class)
                .hasMessageContaining(EMAIL)
                .hasMessageContaining("User not found");

        verifyNoInteractions(findRoleByName, existsByUserIdAndRoleId, repository);
    }

    @Test
    @DisplayName("Should fail when the MASTER role does not exist")
    void shouldFailWhenRoleIsMissing() {
        when(findUserByEmail.execute(EMAIL)).thenReturn(Result.success(user));
        when(findRoleByName.execute("MASTER")).thenReturn(Result.notFound("Role not found"));

        assertThatThrownBy(() -> useCase.execute())
                .isInstanceOf(InternalServerErrorException.class)
                .hasMessageContaining("MASTER")
                .hasMessageContaining("Role not found");

        verifyNoInteractions(existsByUserIdAndRoleId, repository);
    }

    @Test
    @DisplayName("Should fail when the existing link cannot be checked")
    void shouldFailWhenLinkCheckFails() {
        when(findUserByEmail.execute(EMAIL)).thenReturn(Result.success(user));
        when(findRoleByName.execute("MASTER")).thenReturn(Result.success(role));
        when(existsByUserIdAndRoleId.execute(user.getId(), role.getId()))
                .thenReturn(Result.failure("Database error", 500));

        assertThatThrownBy(() -> useCase.execute())
                .isInstanceOf(InternalServerErrorException.class)
                .hasMessageContaining("Database error");

        verifyNoInteractions(repository);
    }
}
