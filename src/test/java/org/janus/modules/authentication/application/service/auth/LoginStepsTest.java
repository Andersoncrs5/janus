package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.mfa.port.in.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LoginSteps")
class LoginStepsTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final Set<AuthenticationMethod> METHODS = Set.of(AuthenticationMethod.PASSWORD);
    private static final UserEntity USER = user(true);
    private static final OpenedSession OPENED = new OpenedSession(SessionEntity.builder().build(), USER);

    @Mock
    IVerifySecondFactorUseCase secondFactor;

    @Mock
    ITrustDeviceUseCase devices;

    @Mock
    LoginChallenges challenges;

    @Mock
    IOpenSessionUseCase openSession;

    @Mock
    LoginJournal journal;

    @InjectMocks
    LoginSteps steps;

    private static UserEntity user(boolean active) {
        return UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").isActive(active).build();
    }

    @Test
    @DisplayName("open a session for who has no second factor, and record it")
    void logsIn() {
        when(openSession.execute(USER, CLIENT, METHODS)).thenReturn(Result.ok(OPENED));

        assertThat(steps.afterFirst(AuthenticationMethod.PASSWORD, USER, CLIENT).getData())
                .isEqualTo(new LoginOutcome.Authenticated(OPENED));

        InOrder order = inOrder(openSession, journal);
        order.verify(openSession).execute(USER, CLIENT, METHODS);
        order.verify(journal).record(eq(USER), eq(CLIENT), argThat(Result::isSuccess));
        verifyNoInteractions(challenges);
    }

    @Test
    @DisplayName("ask who has a second factor for it, and open no session yet")
    void secondFactor() {
        LoginOutcome.SecondFactorRequired challenge =
                new LoginOutcome.SecondFactorRequired("mfa", OffsetDateTime.now());
        when(secondFactor.isEnabled(USER.getId())).thenReturn(true);
        when(challenges.create(new WaitingLogin(USER.getId(), AuthenticationMethod.PASSWORD))).thenReturn(challenge);

        assertThat(steps.afterFirst(AuthenticationMethod.PASSWORD, USER, CLIENT).getData()).isSameAs(challenge);

        verify(journal).needsSecondFactor(USER, CLIENT);
        verifyNoInteractions(openSession);
    }

    @Test
    @DisplayName("tell that the account is not active, with or without a second factor")
    void inactiveAccount() {
        UserEntity inactive = user(false);
        Result<OpenedSession> refusal =
                Result.<OpenedSession>forbidden("not active").withCode("account_not_active");
        when(openSession.execute(inactive, CLIENT, METHODS)).thenReturn(refusal);

        assertThat(steps.afterFirst(AuthenticationMethod.PASSWORD, inactive, CLIENT))
                .returns(403, Result::getStatus)
                .returns("account_not_active", Result::getCode);

        verify(journal).record(inactive, CLIENT, refusal);
        verifyNoInteractions(secondFactor, devices, challenges);
    }

    @Test
    @DisplayName("ask for no second factor on a device that the user trusts, and do not say that there were two")
    void trustedDevice() {
        when(secondFactor.isEnabled(USER.getId())).thenReturn(true);
        when(devices.isTrusted(USER.getId(), CLIENT)).thenReturn(true);
        when(openSession.execute(USER, CLIENT, METHODS)).thenReturn(Result.ok(OPENED));

        assertThat(steps.afterFirst(AuthenticationMethod.PASSWORD, USER, CLIENT).getData())
                .isEqualTo(new LoginOutcome.Authenticated(OPENED));

        verify(openSession).execute(USER, CLIENT, METHODS);
        verifyNoInteractions(challenges);
    }
}
