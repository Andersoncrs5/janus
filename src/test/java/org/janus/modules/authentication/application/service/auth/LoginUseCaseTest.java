package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.dto.loginattempt.CreateLoginAttemptDTO;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.port.in.loginattempt.ICountFailedLoginAttemptsByIpUseCase;
import org.janus.modules.authentication.port.in.loginattempt.ICountFailedLoginAttemptsByUserIdUseCase;
import org.janus.modules.authentication.port.in.loginattempt.ICreateLoginAttemptUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IFindUserCredentialsByUserIdUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.PasswordEncoderPort;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LoginUseCase")
class LoginUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final LoginUserDTO DTO = new LoginUserDTO("user@janus.org", "the password");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email(DTO.email()).build();

    @Mock
    IFindUserByEmailUseCase findUserByEmail;

    @Mock
    IFindUserCredentialsByUserIdUseCase findCredentials;

    @Mock
    PasswordEncoderPort passwordEncoder;

    @Mock
    ICreateLoginAttemptUseCase createLoginAttempt;

    @Mock
    ICountFailedLoginAttemptsByUserIdUseCase countFailedAttemptsByUserId;

    @Mock
    ICountFailedLoginAttemptsByIpUseCase countFailedAttemptsByIp;

    @Mock
    IOpenSessionUseCase openSession;

    @InjectMocks
    LoginUseCase useCase;

    @Captor
    ArgumentCaptor<CreateLoginAttemptDTO> attempt;

    @BeforeEach
    void setUp() {
        lenient().when(countFailedAttemptsByIp.execute(eq("10.0.0.7"), any())).thenReturn(Result.ok(0L));
        lenient().when(countFailedAttemptsByUserId.execute(eq(USER.getId()), any())).thenReturn(Result.ok(0L));
        lenient().when(findUserByEmail.execute(DTO.email())).thenReturn(Result.ok(USER));
        lenient().when(findCredentials.execute(USER.getId()))
                .thenReturn(Result.ok(UserCredentialsEntity.builder().passwordHash("hash").build()));
        lenient().when(createLoginAttempt.execute(any(), any())).thenReturn(Result.created(new LoginAttemptEntity()));
    }

    private void assertRecorded(UUID userId, String failure) {
        verify(createLoginAttempt).execute(attempt.capture(), eq(userId));
        assertThat(attempt.getValue()).isEqualTo(
                new CreateLoginAttemptDTO("user@janus.org", "10.0.0.7", "JUnit", failure == null, failure));
    }

    @Test
    @DisplayName("records the attempt and then opens a session")
    void logsIn() {
        TokenResponse tokens = new TokenResponse("token", null, "refresh", null, null, List.of());
        when(passwordEncoder.matches("the password", "hash")).thenReturn(true);
        when(openSession.execute(USER, CLIENT)).thenReturn(Result.ok(tokens));

        Result<TokenResponse> result = useCase.execute(DTO, CLIENT);

        assertThat(result.getData()).isSameAs(tokens);
        assertRecorded(USER.getId(), null);
        InOrder order = inOrder(createLoginAttempt, openSession);
        order.verify(createLoginAttempt).execute(any(), any());
        order.verify(openSession).execute(USER, CLIENT);
    }

    @Test
    @DisplayName("gives the same answer for an unknown e-mail, a missing password and a wrong one")
    void invalidCredentials() {
        when(passwordEncoder.matches(any(), any())).thenReturn(false);
        Result<TokenResponse> wrongPassword = useCase.execute(DTO, CLIENT);
        when(findCredentials.execute(USER.getId())).thenReturn(Result.notFound("none"));
        Result<TokenResponse> withoutPassword = useCase.execute(DTO, CLIENT);
        when(findUserByEmail.execute(DTO.email())).thenReturn(Result.notFound("none"));
        Result<TokenResponse> unknownEmail = useCase.execute(DTO, CLIENT);

        assertThat(List.of(wrongPassword, withoutPassword, unknownEmail)).allSatisfy(result -> {
            assertThat(result.getStatus()).isEqualTo(401);
            assertThat(result.getFirstError()).isEqualTo("Invalid credentials");
        });
        verify(createLoginAttempt, times(3)).execute(attempt.capture(), any());
        assertThat(attempt.getAllValues()).extracting(CreateLoginAttemptDTO::failureReason)
                .containsExactly("INVALID_PASSWORD", "CREDENTIALS_NOT_FOUND", "USER_NOT_FOUND");
        verifyNoInteractions(openSession);
    }

    @Test
    @DisplayName("blocks an address with too many failures before it looks at the user")
    void blocksAddress() {
        when(countFailedAttemptsByIp.execute(eq("10.0.0.7"), any())).thenReturn(Result.ok(3L));

        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(429);
        assertRecorded(null, "IP_TEMPORARILY_BLOCKED");
        verifyNoInteractions(findUserByEmail, passwordEncoder, openSession);
    }

    @Test
    @DisplayName("locks an account with too many failures before it looks at the password")
    void locksAccount() {
        when(countFailedAttemptsByUserId.execute(eq(USER.getId()), any())).thenReturn(Result.ok(3L));

        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(423);
        assertRecorded(USER.getId(), "USER_TEMPORARILY_LOCKED");
        verifyNoInteractions(passwordEncoder, openSession);
    }

    @Test
    @DisplayName("lets nobody in when the attempt cannot be recorded")
    void withoutRecord() {
        when(passwordEncoder.matches(any(), any())).thenReturn(true);
        when(createLoginAttempt.execute(any(), any())).thenReturn(Result.badRequest("Invalid address"));

        assertThatThrownBy(() -> useCase.execute(DTO, CLIENT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Invalid address");
        verifyNoInteractions(openSession);
    }
}
