package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChangePasswordUseCase")
class ChangePasswordUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final ChangePasswordDTO DTO = new ChangePasswordDTO("current", "next");
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();

    @Mock
    LoginLimits limits;

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    IVerifyPasswordUseCase verifyPassword;

    @Mock
    ISetPasswordUseCase setPassword;

    @Mock
    IOpenSessionUseCase openSession;

    @InjectMocks
    ChangePasswordUseCase useCase;

    @BeforeEach
    void setUp() {
        lenient().when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
        lenient().when(limits.attempt("user@janus.org", CLIENT)).thenReturn(Optional.empty());
        lenient().when(verifyPassword.execute(USER.getId(), "current")).thenReturn(true);
    }

    @Test
    @DisplayName("sets the password and opens a session after checking the current one")
    void changes() {
        TokenResponse tokens = new TokenResponse("token", null, "refresh", null, null, List.of());
        when(setPassword.execute(USER.getId(), "next")).thenReturn(Result.ok());
        when(openSession.execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSWORD))).thenReturn(Result.ok(tokens));

        assertThat(useCase.execute(USER.getId(), DTO, CLIENT).getData()).isSameAs(tokens);

        InOrder order = inOrder(limits, verifyPassword, setPassword, openSession);
        order.verify(limits).attempt("user@janus.org", CLIENT);
        order.verify(verifyPassword).execute(USER.getId(), "current");
        order.verify(limits).succeeded("user@janus.org", CLIENT);
        order.verify(setPassword).execute(USER.getId(), "next");
        order.verify(openSession).execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSWORD));
    }

    @Test
    @DisplayName("changes nothing with a wrong password, which counts as a guess")
    void wrongPassword() {
        when(verifyPassword.execute(USER.getId(), "current")).thenReturn(false);

        assertThat(useCase.execute(USER.getId(), DTO, CLIENT))
                .returns(403, Result::getStatus)
                .returns("wrong_password", Result::getCode);
        verify(limits, never()).succeeded(any(), any());
        verifyNoInteractions(setPassword, openSession);
    }

    @Test
    @DisplayName("does not look at the password after too many guesses")
    void blocked() {
        when(limits.attempt("user@janus.org", CLIENT)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(useCase.execute(USER.getId(), DTO, CLIENT))
                .returns(429, Result::getStatus)
                .returns("too_many_attempts", Result::getCode)
                .returns(Duration.ofSeconds(30), Result::getRetryAfter);
        verifyNoInteractions(verifyPassword, setPassword, openSession);
    }

    @Test
    @DisplayName("opens no session when the new password is refused")
    void refusedPassword() {
        when(setPassword.execute(USER.getId(), "next")).thenReturn(Result.badRequest("weak"));

        assertThat(useCase.execute(USER.getId(), DTO, CLIENT).getError()).isEqualTo("weak");
        verifyNoInteractions(openSession);
    }
}
