package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.IVerifyPasswordUseCase;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("IdentityConfirmation")
class IdentityConfirmationTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();

    @Mock
    LoginLimits limits;

    @Mock
    IVerifyPasswordUseCase verifyPassword;

    @Mock
    IVerifySecondFactorUseCase secondFactor;

    @InjectMocks
    IdentityConfirmation confirmation;

    @BeforeEach
    void setUp() {
        lenient().when(limits.attempt("user@janus.org", CLIENT)).thenReturn(Optional.empty());
        lenient().when(limits.check(any(), any(), any())).thenCallRealMethod();
        lenient().when(verifyPassword.execute(USER.getId(), "current")).thenReturn(true);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "123456")
    @DisplayName("confirms who has the password, whatever the code when there is no second factor")
    void confirms(String code) {
        assertThat(confirmation.confirm(USER, "current", code, CLIENT).getData())
                .containsExactly(AuthenticationMethod.PASSWORD);

        InOrder order = inOrder(limits, verifyPassword);
        order.verify(limits).attempt("user@janus.org", CLIENT);
        order.verify(verifyPassword).execute(USER.getId(), "current");
        order.verify(limits).succeeded("user@janus.org", CLIENT);
        verify(secondFactor, never()).execute(any(), any());
    }

    @Test
    @DisplayName("confirms who has the password and the code, and says that they gave both")
    void confirmsBoth() {
        when(secondFactor.isEnabled(USER.getId())).thenReturn(true);
        when(secondFactor.execute(USER.getId(), "123456")).thenReturn(Result.ok());

        assertThat(confirmation.confirm(USER, "current", "123456", CLIENT).getData())
                .containsExactlyInAnyOrder(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    @DisplayName("asks who has a second factor for the code")
    void missingCode(String code) {
        when(secondFactor.isEnabled(USER.getId())).thenReturn(true);

        assertThat(confirmation.confirm(USER, "current", code, CLIENT))
                .returns(403, Result::getStatus)
                .returns("mfa_required", Result::getCode);

        verify(secondFactor, never()).execute(any(), any());
    }

    @Test
    @DisplayName("refuses a wrong code")
    void wrongCode() {
        when(secondFactor.isEnabled(USER.getId())).thenReturn(true);
        when(secondFactor.execute(USER.getId(), "123456"))
                .thenReturn(Result.<Void>forbidden("wrong").withCode("invalid_code"));

        assertThat(confirmation.confirm(USER, "current", "123456", CLIENT))
                .returns(403, Result::getStatus)
                .returns("invalid_code", Result::getCode);
    }

    @Test
    @DisplayName("refuses a wrong password, which counts as a guess, and does not say whether there is a second factor")
    void wrongPassword() {
        when(verifyPassword.execute(USER.getId(), "wrong")).thenReturn(false);

        assertThat(confirmation.confirm(USER, "wrong", "123456", CLIENT))
                .returns(403, Result::getStatus)
                .returns("wrong_password", Result::getCode)
                .returns("The current password is wrong", Result::getError);

        verify(limits, never()).succeeded(any(), any());
        verifyNoInteractions(secondFactor);
    }

    @Test
    @DisplayName("does not look at the password after too many guesses")
    void blocked() {
        when(limits.attempt("user@janus.org", CLIENT)).thenReturn(Optional.of(Duration.ofSeconds(30)));

        assertThat(confirmation.confirm(USER, "current", null, CLIENT))
                .returns(429, Result::getStatus)
                .returns("too_many_attempts", Result::getCode)
                .returns(Duration.ofSeconds(30), Result::getRetryAfter);

        verifyNoInteractions(verifyPassword, secondFactor);
    }
}
