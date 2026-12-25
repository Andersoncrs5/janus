package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.session.AccessTokenDTO;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.modules.authentication.application.service.auth.IdentityConfirmation;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.modules.passkey.port.in.passkey.IVerifyPasskeyUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("StepUpUseCase")
class StepUpUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);
    private static final Set<AuthenticationMethod> METHODS = Set.of(AuthenticationMethod.PASSWORD);
    private static final StepUpDTO DTO = new StepUpDTO("password", "123456");
    private static final AuthenticationCredentialDTO CREDENTIAL = new AuthenticationCredentialDTO("credential", null);
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final SessionEntity SESSION = SessionEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    IdentityConfirmation confirmation;

    @Mock
    IVerifyPasskeyUseCase passkeys;

    @Mock
    SessionRepository sessions;

    @Mock
    SessionTokens tokens;

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    StepUpUseCase useCase;

    @BeforeEach
    void setUp() {
        lenient().when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
    }

    private Result<AccessTokenDTO> stepUp() {
        return useCase.withPassword(USER.getId(), SESSION.getId(), DTO, CLIENT);
    }

    @Test
    @DisplayName("records in the session that the user proved again who they are, and gives a token that says so")
    void confirms() {
        when(confirmation.confirm(USER, "password", "123456", CLIENT)).thenReturn(Result.ok(METHODS));
        when(sessions.authenticate(SESSION.getId(), new Authentication(NOW, METHODS))).thenReturn(Optional.of(SESSION));
        when(tokens.accessToken(SESSION, USER)).thenReturn(new SignedToken("signed", "id", NOW.plusMinutes(15)));

        assertThat(stepUp().getData()).isEqualTo(new AccessTokenDTO("signed", NOW.plusMinutes(15)));

        InOrder order = inOrder(confirmation, sessions, tokens);
        order.verify(confirmation).confirm(USER, "password", "123456", CLIENT);
        order.verify(sessions).authenticate(any(), any());
        order.verify(tokens).accessToken(SESSION, USER);
    }

    @Test
    @DisplayName("does not touch the session of who does not confirm who they are")
    void notConfirmed() {
        when(confirmation.confirm(USER, "password", "123456", CLIENT)).thenReturn(Result.forbidden("wrong"));

        assertThat(stepUp().getError()).isEqualTo("wrong");

        verifyNoInteractions(sessions, tokens);
    }

    @Test
    @DisplayName("asks for a passkey of the user")
    void passkeyOptions() {
        RequestOptionsDTO options = new RequestOptionsDTO("challenge", 1, "janus.org", List.of(), "required");
        when(passkeys.options(USER.getId())).thenReturn(options);

        assertThat(useCase.passkeyOptions(USER.getId())).isSameAs(options);
    }

    @Test
    @DisplayName("accepts a passkey of the user instead of the password")
    void passkey() {
        when(passkeys.execute(USER.getId(), CREDENTIAL)).thenReturn(Result.ok(USER.getId()));
        when(sessions.authenticate(SESSION.getId(), new Authentication(NOW, Set.of(AuthenticationMethod.PASSKEY))))
                .thenReturn(Optional.of(SESSION));
        when(tokens.accessToken(SESSION, USER)).thenReturn(new SignedToken("signed", "id", NOW.plusMinutes(15)));

        assertThat(useCase.withPasskey(USER.getId(), SESSION.getId(), CREDENTIAL).getData())
                .isEqualTo(new AccessTokenDTO("signed", NOW.plusMinutes(15)));

        verifyNoInteractions(confirmation);
    }

    @Test
    @DisplayName("does not touch the session when the passkey is refused")
    void refusedPasskey() {
        when(passkeys.execute(USER.getId(), CREDENTIAL))
                .thenReturn(Result.<UUID>forbidden("of somebody else").withCode("unknown_passkey"));

        assertThat(useCase.withPasskey(USER.getId(), SESSION.getId(), CREDENTIAL))
                .returns(403, Result::getStatus)
                .returns("unknown_passkey", Result::getCode);

        verifyNoInteractions(sessions, tokens);
    }

    @Test
    @DisplayName("gives no token when the session ended in the meantime")
    void endedSession() {
        when(confirmation.confirm(USER, "password", "123456", CLIENT)).thenReturn(Result.ok(METHODS));
        when(sessions.authenticate(any(), any())).thenReturn(Optional.empty());

        assertThat(stepUp()).returns(401, Result::getStatus).returns("invalid_token", Result::getCode);

        verifyNoInteractions(tokens);
    }
}
