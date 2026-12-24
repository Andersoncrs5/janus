package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.authentication.port.out.LoginAttemptRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LoginUseCase")
class LoginUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final String EMAIL = "user@janus.org";
    private static final LoginUserDTO DTO = new LoginUserDTO(" User@Janus.org ", "the password");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email(EMAIL).build();

    @Mock
    LoginLimits limits;

    @Mock
    IFindUserByEmailUseCase findUserByEmail;

    @Mock
    IVerifyPasswordUseCase verifyPassword;

    @Mock
    IOpenSessionUseCase openSession;

    @Mock
    LoginAttemptRepository attempts;

    @InjectMocks
    LoginUseCase useCase;

    @Captor
    ArgumentCaptor<LoginAttemptEntity> attempt;

    @BeforeEach
    void setUp() {
        lenient().when(limits.attempt(EMAIL, CLIENT)).thenReturn(Optional.empty());
        lenient().when(findUserByEmail.execute(EMAIL)).thenReturn(Result.ok(USER));
    }

    private void assertRecorded(UUID userId, String failure) {
        verify(attempts).insert(attempt.capture());
        assertThat(attempt.getValue())
                .returns(userId, LoginAttemptEntity::getUserId)
                .returns(EMAIL, LoginAttemptEntity::getEmailAttempted)
                .returns("10.0.0.7", LoginAttemptEntity::getIpAddress)
                .returns("JUnit", LoginAttemptEntity::getUserAgent)
                .returns(failure == null, LoginAttemptEntity::getSuccess)
                .returns(failure, LoginAttemptEntity::getFailureReason);
    }

    @Test
    @DisplayName("opens a session for who knows the password")
    void logsIn() {
        TokenResponse tokens = new TokenResponse("token", null, "refresh", null, null, List.of());
        when(verifyPassword.execute(USER.getId(), "the password")).thenReturn(true);
        when(openSession.execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSWORD))).thenReturn(Result.ok(tokens));

        assertThat(useCase.execute(DTO, CLIENT).getData()).isSameAs(tokens);

        assertRecorded(USER.getId(), null);
        InOrder order = inOrder(limits, verifyPassword, openSession, attempts);
        order.verify(limits).attempt(EMAIL, CLIENT);
        order.verify(verifyPassword).execute(any(), any());
        order.verify(limits).succeeded(EMAIL, CLIENT);
        order.verify(openSession).execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSWORD));
        order.verify(attempts).insert(any());
    }

    static Stream<Arguments> strangers() {
        return Stream.of(
                argumentSet("wrong password", Result.ok(USER), USER.getId()),
                argumentSet("unknown e-mail", Result.notFound("none"), null));
    }

    @ParameterizedTest
    @MethodSource("strangers")
    @DisplayName("gives the same answer for a wrong password and for an unknown e-mail")
    void invalidCredentials(Result<UserEntity> user, UUID userId) {
        when(findUserByEmail.execute(EMAIL)).thenReturn(user);
        when(verifyPassword.execute(userId, "the password")).thenReturn(false);

        assertThat(useCase.execute(DTO, CLIENT))
                .returns(401, Result::getStatus)
                .returns("invalid_credentials", Result::getCode)
                .returns("Invalid credentials", Result::getError);

        assertRecorded(userId, "invalid_credentials");
        verify(limits, never()).succeeded(any(), any());
        verifyNoInteractions(openSession);
    }

    @Test
    @DisplayName("does not even look at the password after too many mistakes")
    void blocked() {
        when(limits.attempt(EMAIL, CLIENT)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(useCase.execute(DTO, CLIENT))
                .returns(429, Result::getStatus)
                .returns("too_many_attempts", Result::getCode)
                .returns(Duration.ofSeconds(30), Result::getRetryAfter);

        assertRecorded(null, "too_many_attempts");
        verifyNoInteractions(findUserByEmail, verifyPassword, openSession);
    }

    @Test
    @DisplayName("records why somebody with the right password did not get in")
    void refusedSession() {
        when(verifyPassword.execute(USER.getId(), "the password")).thenReturn(true);
        when(openSession.execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSWORD)))
                .thenReturn(Result.<TokenResponse>forbidden("not active").withCode("account_not_active"));

        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(403);
        assertRecorded(USER.getId(), "account_not_active");
    }
}
