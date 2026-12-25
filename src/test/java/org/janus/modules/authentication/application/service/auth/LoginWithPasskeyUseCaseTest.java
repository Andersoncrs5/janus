package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.modules.passkey.port.in.passkey.IVerifyPasskeyUseCase;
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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LoginWithPasskeyUseCase")
class LoginWithPasskeyUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final AuthenticationCredentialDTO CREDENTIAL = new AuthenticationCredentialDTO("credential", null);
    private static final UserEntity USER =
            UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();

    @Mock
    IVerifyPasskeyUseCase passkeys;

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    IOpenSessionUseCase openSession;

    @Mock
    LoginJournal journal;

    @InjectMocks
    LoginWithPasskeyUseCase useCase;

    @Test
    @DisplayName("asks for a passkey of anybody, because it does not know who is there")
    void options() {
        RequestOptionsDTO options = new RequestOptionsDTO("challenge", 1, "janus.org", List.of(), "required");
        when(passkeys.options(null)).thenReturn(options);

        assertThat(useCase.options()).isSameAs(options);
    }

    @Test
    @DisplayName("opens a session for the user of the passkey")
    void logsIn() {
        Result<OpenedSession> session = Result.ok(new OpenedSession(SessionEntity.builder().build(), USER));
        when(passkeys.execute(null, CREDENTIAL)).thenReturn(Result.ok(USER.getId()));
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
        when(openSession.execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSKEY))).thenReturn(session);

        assertThat(useCase.execute(CREDENTIAL, CLIENT)).isSameAs(session);

        InOrder order = inOrder(passkeys, openSession, journal);
        order.verify(passkeys).execute(null, CREDENTIAL);
        order.verify(openSession).execute(USER, CLIENT, Set.of(AuthenticationMethod.PASSKEY));
        order.verify(journal).record(USER, CLIENT, session);
    }

    @Test
    @DisplayName("records that somebody tried to enter an account that is not active")
    void inactive() {
        Result<OpenedSession> refusal =
                Result.<OpenedSession>forbidden("This account is not active").withCode("account_not_active");
        when(passkeys.execute(null, CREDENTIAL)).thenReturn(Result.ok(USER.getId()));
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
        when(openSession.execute(any(), any(), any())).thenReturn(refusal);

        assertThat(useCase.execute(CREDENTIAL, CLIENT)).isSameAs(refusal);

        verify(journal).record(USER, CLIENT, refusal);
    }

    @Test
    @DisplayName("tells why a passkey was refused, as a login does")
    void refused() {
        when(passkeys.execute(null, CREDENTIAL))
                .thenReturn(Result.<UUID>forbidden("cannot be trusted").withCode("invalid_passkey"));

        assertThat(useCase.execute(CREDENTIAL, CLIENT))
                .returns(401, Result::getStatus)
                .returns("invalid_passkey", Result::getCode)
                .returns("cannot be trusted", Result::getError);

        verify(journal).refused("invalid_passkey");
        verifyNoInteractions(findUserById, openSession);
    }

    @Test
    @DisplayName("does not know the passkeys of who deleted the account")
    void deletedUser() {
        when(passkeys.execute(null, CREDENTIAL)).thenReturn(Result.ok(USER.getId()));
        when(findUserById.execute(USER.getId())).thenReturn(Result.notFound("gone"));

        assertThat(useCase.execute(CREDENTIAL, CLIENT))
                .returns(401, Result::getStatus)
                .returns("unknown_passkey", Result::getCode);
        verify(journal).refused("unknown_passkey");
        verifyNoInteractions(openSession);
    }
}
