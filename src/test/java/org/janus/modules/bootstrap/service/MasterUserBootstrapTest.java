package org.janus.modules.bootstrap.service;

import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MasterUserBootstrap")
class MasterUserBootstrapTest {

    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();

    @Spy
    BootstrapProperties properties = BootstrapConfig.sample(Map.of());

    @Mock
    UserRepository userRepository;

    @Mock
    ICreateUserUseCase createUser;

    @Mock
    ICreateUserCredentialsUseCase createUserCredentials;

    @Mock
    IAssignRoleBySlugUseCase assignRole;

    @InjectMocks
    MasterUserBootstrap step;

    @Captor
    ArgumentCaptor<CreateUserDTO> user;

    @Captor
    ArgumentCaptor<CreateUserCredentialsDTO> credentials;

    @Test
    @DisplayName("creates the user, then the password, then assigns every configured role")
    void createsMaster() {
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.empty());
        when(createUser.execute(any())).thenReturn(Result.created(USER));
        when(createUserCredentials.execute(any(), any())).thenReturn(Result.created(new UserCredentialsEntity()));
        when(assignRole.execute(any(), any())).thenReturn(Result.ok());

        step.execute();

        InOrder order = inOrder(createUser, createUserCredentials, assignRole);
        order.verify(createUser).execute(user.capture());
        order.verify(createUserCredentials).execute(credentials.capture(), eq(USER.getId()));
        order.verify(assignRole).execute(USER.getId(), "master");
        order.verify(assignRole).execute(USER.getId(), "support");
        assertThat(user.getValue())
                .returns("root@janus.org", CreateUserDTO::getEmail)
                .returns("root", CreateUserDTO::getUsername)
                .returns("The Master", CreateUserDTO::getFullName);
        assertThat(credentials.getValue().passwordHash()).isEqualTo("a good password");
    }

    @Test
    @DisplayName("only assigns the roles when the user exists")
    void existingUser() {
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.of(USER));
        when(assignRole.execute(any(), any())).thenReturn(Result.ok());

        step.execute();

        verify(assignRole).execute(USER.getId(), "master");
        verify(assignRole).execute(USER.getId(), "support");
        verifyNoInteractions(createUser, createUserCredentials);
    }

    @Test
    @DisplayName("does not invent a password when none is configured")
    void withoutPassword() {
        MasterUserBootstrap unconfigured = new MasterUserBootstrap(
                BootstrapConfig.sample(Map.of("janus.bootstrap.master.password", "")),
                userRepository, createUser, createUserCredentials, assignRole);
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.empty());

        assertThatThrownBy(unconfigured::execute)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("There is no master user: set JANUS_BOOTSTRAP_MASTER_PASSWORD to create root@janus.org");
        verifyNoInteractions(createUser, createUserCredentials, assignRole);
    }

    @Test
    @DisplayName("needs no password once the user exists")
    void existingUserWithoutPassword() {
        MasterUserBootstrap unconfigured = new MasterUserBootstrap(
                BootstrapConfig.sample(Map.of("janus.bootstrap.master.password", "")),
                userRepository, createUser, createUserCredentials, assignRole);
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.of(USER));
        when(assignRole.execute(any(), any())).thenReturn(Result.ok());

        assertThatCode(unconfigured::execute).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("stops the start, and says why, when the user cannot be created")
    void cannotCreate() {
        when(userRepository.findByEmail(any())).thenReturn(Optional.empty());
        when(createUser.execute(any())).thenReturn(Result.conflict("Username already exists"));

        assertThatThrownBy(() -> step.execute())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Username already exists");
        verifyNoInteractions(createUserCredentials, assignRole);
    }

    @Test
    @DisplayName("stops the start when a configured role does not exist")
    void unknownRole() {
        when(userRepository.findByEmail(any())).thenReturn(Optional.of(USER));
        when(assignRole.execute(USER.getId(), "master")).thenReturn(Result.notFound("The role 'master' does not exist"));

        assertThatThrownBy(() -> step.execute()).hasMessageContaining("The role 'master' does not exist");
        verifyNoMoreInteractions(assignRole);
    }
}
