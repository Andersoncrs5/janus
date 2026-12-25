package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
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
    private static final Set<AuthenticationMethod> METHODS = Set.of(AuthenticationMethod.PASSWORD);
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email(EMAIL).isActive(true).build();
    private static final OpenedSession OPENED = new OpenedSession(SessionEntity.builder().build(), USER);

    @Mock
    LoginLimits limits;

    @Mock
    IFindUserByEmailUseCase findUserByEmail;

    @Mock
    IVerifyPasswordUseCase verifyPassword;

    @Mock
    IVerifySecondFactorUseCase secondFactor;

    @Mock
    LoginChallenges challenges;

    @Mock
    IOpenSessionUseCase openSession;

    @Mock
    LoginJournal journal;

    @InjectMocks
    LoginUseCase useCase;

    @BeforeEach
    void setUp() {
        lenient().when(limits.attempt(EMAIL, CLIENT)).thenReturn(Optional.empty());
        lenient().when(limits.check(any(), any(), any())).thenCallRealMethod();
        lenient().when(findUserByEmail.execute(EMAIL)).thenReturn(Result.ok(USER));
        lenient().when(verifyPassword.execute(USER.getId(), "the password")).thenReturn(true);
    }

    @Test
    @DisplayName("opens a session for who knows the password")
    void logsIn() {
        when(openSession.execute(USER, CLIENT, METHODS)).thenReturn(Result.ok(OPENED));

        assertThat(useCase.execute(DTO, CLIENT).getData()).isEqualTo(new LoginOutcome.Authenticated(OPENED));

        InOrder order = inOrder(limits, verifyPassword, openSession, journal);
        order.verify(limits).attempt(EMAIL, CLIENT);
        order.verify(verifyPassword).execute(USER.getId(), "the password");
        order.verify(limits).succeeded(EMAIL, CLIENT);
        order.verify(openSession).execute(USER, CLIENT, METHODS);
        order.verify(journal).record(eq(USER), eq(CLIENT), argThat(Result::isSuccess));
        verifyNoInteractions(challenges);
    }

    @Test
    @DisplayName("asks who has a second factor for it, and opens no session yet")
    void secondFactor() {
        LoginOutcome.SecondFactorRequired challenge =
                new LoginOutcome.SecondFactorRequired("mfa", OffsetDateTime.now());
        when(secondFactor.isEnabled(USER.getId())).thenReturn(true);
        when(challenges.create(USER.getId())).thenReturn(challenge);

        assertThat(useCase.execute(DTO, CLIENT).getData()).isSameAs(challenge);

        verify(limits).succeeded(EMAIL, CLIENT);
        verify(journal).needsSecondFactor(USER, CLIENT);
        verifyNoInteractions(openSession);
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
                .returns("Wrong e-mail or password", Result::getError);

        verify(journal).failed(EMAIL, userId, CLIENT, "invalid_credentials");
        verify(limits, never()).succeeded(any(), any());
        verifyNoInteractions(secondFactor, openSession);
    }

    @Test
    @DisplayName("does not even look at the password after too many mistakes")
    void blocked() {
        when(limits.attempt(EMAIL, CLIENT)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(useCase.execute(DTO, CLIENT))
                .returns(429, Result::getStatus)
                .returns("too_many_attempts", Result::getCode)
                .returns(Duration.ofSeconds(30), Result::getRetryAfter);

        verify(journal).failed(EMAIL, null, CLIENT, "too_many_attempts");
        verifyNoInteractions(findUserByEmail, verifyPassword, openSession);
    }

    @Test
    @DisplayName("tells who has the right password that the account is not active, with or without a second factor")
    void inactiveAccount() {
        UserEntity inactive = UserEntity.builder().id(USER.getId()).email(EMAIL).isActive(false).build();
        when(findUserByEmail.execute(EMAIL)).thenReturn(Result.ok(inactive));
        Result<OpenedSession> refusal =
                Result.<OpenedSession>forbidden("not active").withCode("account_not_active");
        when(openSession.execute(inactive, CLIENT, METHODS)).thenReturn(refusal);

        assertThat(useCase.execute(DTO, CLIENT).getStatus()).isEqualTo(403);

        verify(journal).record(inactive, CLIENT, refusal);
        verifyNoInteractions(secondFactor, challenges);
    }
}
