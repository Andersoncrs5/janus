package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RegisterUseCase")
class RegisterUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final CreateUserDTO DTO = new CreateUserDTO("new@janus.org", "new_user", "New User", "the password");

    @Mock
    ICreateUserUseCase createUser;

    @Mock
    ICreateUserCredentialsUseCase createUserCredentials;

    @Mock
    IOpenSessionUseCase openSession;

    @InjectMocks
    RegisterUseCase useCase;

    @Captor
    ArgumentCaptor<CreateUserCredentialsDTO> credentials;

    private final UserEntity user = UserEntity.builder().id(UUID.randomUUID()).build();

    @Test
    @DisplayName("creates the user, then the password, then opens a session")
    void registers() {
        TokenResponse tokens = new TokenResponse("token", null, "refresh", null, null, List.of());
        when(createUser.execute(DTO)).thenReturn(Result.ok(user));
        when(createUserCredentials.execute(any(), any())).thenReturn(Result.ok(new UserCredentialsEntity()));
        when(openSession.execute(user, CLIENT)).thenReturn(Result.ok(tokens));

        Result<TokenResponse> result = useCase.execute(DTO, CLIENT);

        assertThat(result.getStatus()).isEqualTo(201);
        assertThat(result.getData()).isSameAs(tokens);
        InOrder order = inOrder(createUser, createUserCredentials, openSession);
        order.verify(createUser).execute(DTO);
        order.verify(createUserCredentials).execute(credentials.capture(), eq(user.getId()));
        order.verify(openSession).execute(user, CLIENT);
        assertThat(credentials.getValue().passwordHash()).isEqualTo("the password");
    }

    @Test
    @DisplayName("stops at the first failure and repeats it")
    void stopsAtFirstFailure() {
        when(createUser.execute(DTO)).thenReturn(Result.conflict("Email already exists"));

        Result<TokenResponse> result = useCase.execute(DTO, CLIENT);

        assertThat(result.getStatus()).isEqualTo(409);
        assertThat(result.getFirstError()).isEqualTo("Email already exists");
        verifyNoInteractions(createUserCredentials, openSession);
    }

    @Test
    @DisplayName("opens no session when the password could not be stored")
    void withoutPassword() {
        when(createUser.execute(DTO)).thenReturn(Result.ok(user));
        when(createUserCredentials.execute(any(), any())).thenReturn(Result.badRequest("Weak password"));

        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(400);
        verifyNoInteractions(openSession);
    }
}
