package org.janus.modules.bootstrap.service;

import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.BootstrapProperties;
import org.junit.jupiter.api.BeforeEach;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MasterUserBootstrap")
class MasterUserBootstrapTest {

    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final UUID MASTER = UUID.randomUUID();
    private static final UUID SUPPORT = UUID.randomUUID();

    @Spy
    BootstrapProperties properties = BootstrapConfig.sample(Map.of());

    @Mock
    UserRepository userRepository;

    @Mock
    ICreateUserUseCase createUser;

    @Mock
    ICreateUserCredentialsUseCase createUserCredentials;

    @Mock
    RoleRepository roleRepository;

    @Mock
    UserRoleRepository userRoleRepository;

    @InjectMocks
    MasterUserBootstrap step;

    @Captor
    ArgumentCaptor<CreateUserDTO> user;

    @Captor
    ArgumentCaptor<CreateUserCredentialsDTO> credentials;

    @Captor
    ArgumentCaptor<UserRoleEntity> assignment;

    @BeforeEach
    void setUp() {
        lenient().when(roleRepository.findBySlug("master"))
                .thenReturn(Optional.of(RoleEntity.builder().id(MASTER).build()));
        lenient().when(roleRepository.findBySlug("support"))
                .thenReturn(Optional.of(RoleEntity.builder().id(SUPPORT).build()));
    }

    @Test
    @DisplayName("creates the user, then the password, then assigns every configured role")
    void createsMaster() {
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.empty());
        when(createUser.execute(any())).thenReturn(Result.created(USER));
        when(createUserCredentials.execute(any(), any())).thenReturn(Result.created(new UserCredentialsEntity()));

        step.execute();

        InOrder order = inOrder(createUser, createUserCredentials, userRoleRepository);
        order.verify(createUser).execute(user.capture());
        order.verify(createUserCredentials).execute(credentials.capture(), eq(USER.getId()));
        order.verify(userRoleRepository).insert(assignment.capture());
        order.verify(userRoleRepository).insert(assignment.capture());
        assertThat(user.getValue())
                .returns("root@janus.org", CreateUserDTO::getEmail)
                .returns("root", CreateUserDTO::getUsername)
                .returns("The Master", CreateUserDTO::getFullName);
        assertThat(credentials.getValue().passwordHash()).isEqualTo("a good password");
        assertThat(assignment.getAllValues())
                .extracting(UserRoleEntity::getUserId, UserRoleEntity::getRoleId)
                .containsExactly(tuple(USER.getId(), MASTER), tuple(USER.getId(), SUPPORT));
    }

    @Test
    @DisplayName("gives an existing user only the roles they lack")
    void completesRoles() {
        when(userRepository.findByEmail("root@janus.org")).thenReturn(Optional.of(USER));
        when(userRoleRepository.existsByUserIdAndRoleId(USER.getId(), MASTER)).thenReturn(true);
        when(userRoleRepository.existsByUserIdAndRoleId(USER.getId(), SUPPORT)).thenReturn(false);

        step.execute();

        verify(userRoleRepository).insert(assignment.capture());
        assertThat(assignment.getValue().getRoleId()).isEqualTo(SUPPORT);
        verifyNoInteractions(createUser, createUserCredentials);
    }

    @Test
    @DisplayName("stops the start, and says why, when the user cannot be created")
    void cannotCreate() {
        when(userRepository.findByEmail(any())).thenReturn(Optional.empty());
        when(createUser.execute(any())).thenReturn(Result.conflict("Username already exists"));

        assertThatThrownBy(() -> step.execute())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Username already exists");
        verifyNoInteractions(createUserCredentials, userRoleRepository);
    }

    @Test
    @DisplayName("stops the start when a configured role does not exist")
    void unknownRole() {
        when(userRepository.findByEmail(any())).thenReturn(Optional.of(USER));
        when(roleRepository.findBySlug("master")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> step.execute()).hasMessage("The role 'master' does not exist");
        verifyNoInteractions(userRoleRepository);
    }
}
