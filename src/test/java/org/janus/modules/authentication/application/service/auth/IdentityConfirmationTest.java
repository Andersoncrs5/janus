package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("IdentityConfirmation")
class IdentityConfirmationTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();

    @Mock
    LoginLimits limits;

    @Mock
    IVerifyPasswordUseCase verifyPassword;

    @InjectMocks
    IdentityConfirmation confirmation;

    @Test
    @DisplayName("confirms who has the password, and says how they proved it")
    void confirms() {
        when(limits.attempt("user@janus.org", CLIENT)).thenReturn(Optional.empty());
        when(verifyPassword.execute(USER.getId(), "current")).thenReturn(true);

        assertThat(confirmation.confirm(USER, "current", CLIENT).getData())
                .containsExactly(AuthenticationMethod.PASSWORD);

        InOrder order = inOrder(limits, verifyPassword);
        order.verify(limits).attempt("user@janus.org", CLIENT);
        order.verify(verifyPassword).execute(USER.getId(), "current");
        order.verify(limits).succeeded("user@janus.org", CLIENT);
    }

    @Test
    @DisplayName("refuses a wrong password, which counts as a guess")
    void wrongPassword() {
        when(limits.attempt("user@janus.org", CLIENT)).thenReturn(Optional.empty());
        when(verifyPassword.execute(USER.getId(), "wrong")).thenReturn(false);

        assertThat(confirmation.confirm(USER, "wrong", CLIENT))
                .returns(403, Result::getStatus)
                .returns("wrong_password", Result::getCode)
                .returns("The current password is wrong", Result::getError);

        verify(limits, never()).succeeded(any(), any());
    }

    @Test
    @DisplayName("does not look at the password after too many guesses")
    void blocked() {
        when(limits.attempt("user@janus.org", CLIENT)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(confirmation.confirm(USER, "current", CLIENT))
                .returns(429, Result::getStatus)
                .returns("too_many_attempts", Result::getCode)
                .returns(Duration.ofSeconds(30), Result::getRetryAfter);

        verifyNoInteractions(verifyPassword);
    }
}
