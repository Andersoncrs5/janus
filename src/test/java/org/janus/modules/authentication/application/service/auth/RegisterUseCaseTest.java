package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.RegistrationProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RegisterUseCase")
class RegisterUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final CreateUserDTO DTO = new CreateUserDTO("new@janus.org", "new_user", "New User", "the password");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    RegistrationProperties properties;

    @Mock
    ICreateUserUseCase createUser;

    @Mock
    ICreateUserCredentialsUseCase createUserCredentials;

    @Mock
    IAssignRoleBySlugUseCase assignRole;

    @Mock
    IOpenSessionUseCase openSession;

    @InjectMocks
    RegisterUseCase useCase;

    @Captor
    ArgumentCaptor<CreateUserCredentialsDTO> credentials;

    @BeforeEach
    void setUp() {
        lenient().when(properties.enabled()).thenReturn(true);
        lenient().when(properties.defaultRole()).thenReturn(Optional.of("user"));
        lenient().when(createUser.execute(DTO)).thenReturn(Result.ok(USER));
        lenient().when(createUserCredentials.execute(any(), any())).thenReturn(Result.ok(new UserCredentialsEntity()));
        lenient().when(assignRole.execute(USER.getId(), "user")).thenReturn(Result.ok());
    }

    @Test
    @DisplayName("creates the user, the password and the default role, and then opens a session")
    void registers() {
        TokenResponse tokens = new TokenResponse("token", null, "refresh", null, null, List.of());
        when(openSession.execute(USER, CLIENT)).thenReturn(Result.ok(tokens));

        Result<TokenResponse> result = useCase.execute(DTO, CLIENT);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isSameAs(tokens);
        InOrder order = inOrder(createUser, createUserCredentials, assignRole, openSession);
        order.verify(createUser).execute(DTO);
        order.verify(createUserCredentials).execute(credentials.capture(), eq(USER.getId()));
        order.verify(assignRole).execute(USER.getId(), "user");
        order.verify(openSession).execute(USER, CLIENT);
        assertThat(credentials.getValue().passwordHash()).isEqualTo("the password");
    }

    @Test
    @DisplayName("gives no role when none is configured")
    void withoutDefaultRole() {
        when(properties.defaultRole()).thenReturn(Optional.empty());
        when(openSession.execute(USER, CLIENT)).thenReturn(Result.ok());

        assertThat(useCase.execute(DTO, CLIENT).isSuccess()).isTrue();
        verifyNoInteractions(assignRole);
    }

    @Test
    @DisplayName("creates nothing while the registration is closed")
    void closed() {
        when(properties.enabled()).thenReturn(false);

        Result<TokenResponse> result = useCase.execute(DTO, CLIENT);

        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getFirstError()).isEqualTo("Registration is closed");
        verifyNoInteractions(createUser, createUserCredentials, assignRole, openSession);
    }

    @Test
    @DisplayName("stops at the first failure and repeats it")
    void stopsAtFirstFailure() {
        when(assignRole.execute(USER.getId(), "user")).thenReturn(Result.notFound("The role 'user' does not exist"));
        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(404);

        when(createUserCredentials.execute(any(), any())).thenReturn(Result.badRequest("Weak password"));
        assertThat(useCase.execute(DTO, CLIENT).getFirstError()).isEqualTo("Weak password");

        when(createUser.execute(DTO)).thenReturn(Result.conflict("Email already exists"));
        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(409);

        verify(assignRole, times(1)).execute(any(), any());
        verifyNoInteractions(openSession);
    }
}
