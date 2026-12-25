package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.CompleteLoginDTO;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.domain.session.WaitingLogin;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.mfa.port.in.IVerifySecondFactorUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CompleteLoginUseCase")
class CompleteLoginUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final String EMAIL = "user@janus.org";
    private static final CompleteLoginDTO DTO = new CompleteLoginDTO("mfa", "123456", null);
    private static final Set<AuthenticationMethod> METHODS =
            Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE);
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email(EMAIL).build();
    private static final OpenedSession OPENED =
            new OpenedSession(SessionEntity.builder().deviceId(UUID.randomUUID()).build(), USER);

    @Mock
    LoginChallenges challenges;

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    IVerifySecondFactorUseCase secondFactor;

    @Mock
    IOpenSessionUseCase openSession;

    @Mock
    ITrustDeviceUseCase devices;

    @Mock
    LoginJournal journal;

    @InjectMocks
    CompleteLoginUseCase useCase;

    @BeforeEach
    void setUp() {
        lenient().when(challenges.find("mfa"))
                .thenReturn(Optional.of(new WaitingLogin(USER.getId(), AuthenticationMethod.PASSWORD)));
        lenient().when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
    }

    @Test
    @DisplayName("opens a session with both factors, after the token of the login is spent")
    void logsIn() {
        when(secondFactor.execute(USER.getId(), "123456")).thenReturn(Result.ok());
        when(challenges.finish("mfa")).thenReturn(true);
        when(openSession.execute(USER, CLIENT, METHODS)).thenReturn(Result.ok(OPENED));

        assertThat(useCase.execute(DTO, CLIENT).getData()).isSameAs(OPENED);

        InOrder order = inOrder(secondFactor, challenges, openSession, journal);
        order.verify(secondFactor).execute(USER.getId(), "123456");
        order.verify(challenges).finish("mfa");
        order.verify(openSession).execute(USER, CLIENT, METHODS);
        order.verify(journal).record(eq(USER), eq(CLIENT), argThat(Result::isSuccess));
        verifyNoInteractions(devices);
    }

    @Test
    @DisplayName("lets the user try again after a wrong code")
    void wrongCode() {
        when(secondFactor.execute(USER.getId(), "123456"))
                .thenReturn(Result.<Void>forbidden("wrong").withCode("invalid_code"));

        Result<OpenedSession> result = useCase.execute(DTO, CLIENT);

        assertThat(result).returns(403, Result::getStatus).returns("invalid_code", Result::getCode);
        verify(journal).record(USER, CLIENT, result);
        verify(challenges, never()).finish(any());
        verifyNoInteractions(openSession, devices);
    }

    private void assertStartsAgain() {
        assertThat(useCase.execute(DTO, CLIENT))
                .returns(401, Result::getStatus)
                .returns("invalid_mfa_token", Result::getCode);
        verifyNoInteractions(openSession, journal);
    }

    @Test
    @DisplayName("asks to start again when the token is unknown, expired or of a deleted user")
    void invalidToken() {
        when(findUserById.execute(USER.getId())).thenReturn(Result.notFound("gone"));
        assertStartsAgain();

        when(challenges.find("mfa")).thenReturn(Optional.empty());
        assertStartsAgain();

        verifyNoInteractions(secondFactor);
    }

    @Test
    @DisplayName("opens one session when the same login is completed twice at the same time")
    void twice() {
        when(secondFactor.execute(USER.getId(), "123456")).thenReturn(Result.ok());
        when(challenges.finish("mfa")).thenReturn(false);

        assertStartsAgain();
    }

    @Test
    @DisplayName("trusts the device when the user asks for it, once they are in")
    void trustsDevice() {
        when(secondFactor.execute(USER.getId(), "123456")).thenReturn(Result.ok());
        when(challenges.finish("mfa")).thenReturn(true);
        when(openSession.execute(USER, CLIENT, METHODS)).thenReturn(Result.ok(OPENED));
        when(devices.trust(any(), any(), anyBoolean())).thenReturn(Result.forbidden("nobody may do it here"));

        assertThat(useCase.execute(new CompleteLoginDTO("mfa", "123456", true), CLIENT).getData()).isSameAs(OPENED);

        InOrder order = inOrder(openSession, devices);
        order.verify(openSession).execute(USER, CLIENT, METHODS);
        order.verify(devices).trust(USER.getId(), OPENED.session().getDeviceId(), true);
    }

    @Test
    @DisplayName("trusts nothing when nobody gets in")
    void refusedLogin() {
        when(secondFactor.execute(USER.getId(), "123456")).thenReturn(Result.ok());
        when(challenges.finish("mfa")).thenReturn(true);
        when(openSession.execute(USER, CLIENT, METHODS)).thenReturn(Result.forbidden("not active"));

        assertThat(useCase.execute(new CompleteLoginDTO("mfa", "123456", true), CLIENT).isFailure()).isTrue();

        verifyNoInteractions(devices);
    }
}
