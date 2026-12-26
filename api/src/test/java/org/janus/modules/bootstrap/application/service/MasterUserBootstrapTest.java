package org.janus.modules.bootstrap.application.service;

import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("MasterUserBootstrap")
class MasterUserBootstrapTest {

    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("root@janus.org").isEmailVerified(true).build();

    @Spy
    BootstrapProperties properties = BootstrapConfig.sample(Map.of());

    @Mock
    AccessRepository accessRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    ICreateUserUseCase createUser;

    @Mock
    IAssignRoleBySlugUseCase assignRole;

    @InjectMocks
    MasterUserBootstrap step;

    @Captor
    ArgumentCaptor<CreateUserDTO> user;

    @Test
    @DisplayName("leaves the users alone once somebody is a master, even if the first one is not anymore")
    void somebodyIsMaster() {
        UserEntity somebody = UserEntity.builder().id(UUID.randomUUID()).build();
        when(accessRepository.findUsersWith("master")).thenReturn(List.of(somebody.getId()));
        when(userRepository.findById(somebody.getId())).thenReturn(Optional.of(somebody));

        step.execute();

        verifyNoInteractions(createUser, assignRole);
    }

    @Test
    @DisplayName("creates the first user, whose e-mail needs no confirmation, and then assigns every configured role")
    void createsMaster() {
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.empty());
        when(createUser.withVerifiedEmail(any())).thenReturn(Result.created(USER));
        when(assignRole.execute(any(), any())).thenReturn(Result.ok());

        step.execute();

        InOrder order = inOrder(createUser, assignRole);
        order.verify(createUser).withVerifiedEmail(user.capture());
        order.verify(assignRole).execute(USER.getId(), "master");
        order.verify(assignRole).execute(USER.getId(), "support");
        assertThat(user.getValue())
                .returns("root@janus.org", CreateUserDTO::getEmail)
                .returns("root", CreateUserDTO::getUsername)
                .returns("The Master", CreateUserDTO::getFullName)
                .returns("a good password", CreateUserDTO::getPassword);
    }

    @Test
    @DisplayName("does not count on a master who is not active or was deleted, and lets the configured user in again")
    void nobodyIsMasterAnymore() {
        UserEntity inactive = UserEntity.builder().id(UUID.randomUUID()).isActive(false).build();
        UUID deleted = UUID.randomUUID();
        when(accessRepository.findUsersWith("master")).thenReturn(List.of(inactive.getId(), deleted));
        when(userRepository.findById(inactive.getId())).thenReturn(Optional.of(inactive));
        when(userRepository.findById(deleted)).thenReturn(Optional.empty());
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.of(USER));
        when(assignRole.execute(any(), any())).thenReturn(Result.ok());

        step.execute();

        verify(assignRole).execute(USER.getId(), "master");
        verify(assignRole).execute(USER.getId(), "support");
        verifyNoInteractions(createUser);
    }

    @Test
    @DisplayName("gives nothing to somebody who registered with the e-mail of the first user and did not confirm it")
    void impostor() {
        UserEntity impostor = UserEntity.builder().id(UUID.randomUUID()).email("root@janus.org").build();
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.of(impostor));

        assertThatThrownBy(step::execute)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("There is no master user, and root@janus.org did not confirm the e-mail: "
                        + "set JANUS_BOOTSTRAP_MASTER_EMAIL to somebody else");
        verifyNoInteractions(createUser, assignRole);
    }

    @Test
    @DisplayName("does not invent a password when none is configured")
    void withoutPassword() {
        when(properties.master()).thenReturn(
                BootstrapConfig.sample(Map.of("janus.bootstrap.master.password", "")).master());
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.empty());

        assertThatThrownBy(step::execute)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("There is no master user: set JANUS_BOOTSTRAP_MASTER_PASSWORD to create root@janus.org");
        verifyNoInteractions(createUser, assignRole);
    }

    @Test
    @DisplayName("stops the start, and says why, when the user cannot be created")
    void cannotCreate() {
        when(userRepository.findByEmail(any())).thenReturn(Optional.empty());
        when(createUser.withVerifiedEmail(any())).thenReturn(Result.conflict("Username already exists"));

        assertThatThrownBy(step::execute)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Username already exists");
        verifyNoInteractions(assignRole);
    }

    @Test
    @DisplayName("stops the start when a configured role does not exist")
    void unknownRole() {
        when(userRepository.findByEmail(any())).thenReturn(Optional.of(USER));
        when(assignRole.execute(USER.getId(), "master"))
                .thenReturn(Result.notFound("The role 'master' does not exist"));

        assertThatThrownBy(step::execute).hasMessageContaining("The role 'master' does not exist");
        verifyNoMoreInteractions(assignRole);
    }
}
