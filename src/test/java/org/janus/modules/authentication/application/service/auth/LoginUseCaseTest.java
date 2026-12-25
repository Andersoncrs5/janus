package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByEmailUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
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
import java.util.Optional;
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
@Tag("unit")
@DisplayName("LoginUseCase")
class LoginUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final String EMAIL = "user@janus.org";
    private static final LoginUserDTO DTO = new LoginUserDTO(" User@Janus.org ", "the password");
    private static final AuthenticationMethod METHOD = AuthenticationMethod.PASSWORD;
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email(EMAIL).isActive(true).build();

    @Mock
    LoginLimits limits;

    @Mock
    IFindUserByEmailUseCase findUserByEmail;

    @Mock
    IVerifyPasswordUseCase verifyPassword;

    @Mock
    LoginSteps steps;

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
    @DisplayName("lets who knows the password go on with the login")
    void goesOn() {
        Result<LoginOutcome> next = Result.ok(new LoginOutcome.EmailNotVerified());
        when(steps.afterFirst(METHOD, USER, CLIENT)).thenReturn(next);

        assertThat(useCase.execute(DTO, CLIENT)).isSameAs(next);

        InOrder order = inOrder(limits, verifyPassword, steps);
        order.verify(limits).attempt(EMAIL, CLIENT);
        order.verify(verifyPassword).execute(USER.getId(), "the password");
        order.verify(limits).succeeded(EMAIL, CLIENT);
        order.verify(steps).afterFirst(METHOD, USER, CLIENT);
        verifyNoInteractions(journal);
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
        verifyNoInteractions(steps);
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
        verifyNoInteractions(findUserByEmail, verifyPassword, steps);
    }
}
