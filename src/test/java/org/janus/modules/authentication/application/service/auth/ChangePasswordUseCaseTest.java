package org.janus.modules.authentication.application.service.auth;

import org.janus.modules.authentication.application.dto.auth.ChangePasswordDTO;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.session.IIssueTokensUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ChangePasswordUseCase")
class ChangePasswordUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final ChangePasswordDTO DTO = new ChangePasswordDTO("current", "next", "123456");
    private static final Set<AuthenticationMethod> METHODS = Set.of(AuthenticationMethod.PASSWORD);
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();

    @Mock
    IFindUserByIdUseCase findUserById;

    @Mock
    IdentityConfirmation confirmation;

    @Mock
    ISetPasswordUseCase setPassword;

    @Mock
    IOpenSessionUseCase openSession;
    @Mock
    IIssueTokensUseCase issueTokens;

    @InjectMocks
    ChangePasswordUseCase useCase;

    @BeforeEach
    void setUp() {
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
    }

    @Test
    @DisplayName("sets the password and opens a session after the user confirms who they are")
    void changes() {
        OpenedSession opened = new OpenedSession(SessionEntity.builder().build(), USER);
        TokenResponse tokens = new TokenResponse("token", null, "refresh", null, null, List.of(), null);
        when(confirmation.confirm(USER, "current", "123456", CLIENT)).thenReturn(Result.ok(METHODS));
        when(setPassword.execute(USER.getId(), "next")).thenReturn(Result.ok());
        when(openSession.execute(USER, CLIENT, METHODS)).thenReturn(Result.ok(opened));
        when(issueTokens.execute(opened)).thenReturn(tokens);

        assertThat(useCase.execute(USER.getId(), DTO, CLIENT).getData()).isSameAs(tokens);

        InOrder order = inOrder(confirmation, setPassword, openSession, issueTokens);
        order.verify(confirmation).confirm(USER, "current", "123456", CLIENT);
        order.verify(setPassword).execute(USER.getId(), "next");
        order.verify(openSession).execute(USER, CLIENT, METHODS);
        order.verify(issueTokens).execute(opened);
    }

    @Test
    @DisplayName("changes nothing when the user does not confirm who they are")
    void notConfirmed() {
        when(confirmation.confirm(USER, "current", "123456", CLIENT)).thenReturn(Result.forbidden("wrong"));

        assertThat(useCase.execute(USER.getId(), DTO, CLIENT).getError()).isEqualTo("wrong");

        verifyNoInteractions(setPassword, openSession, issueTokens);
    }

    @Test
    @DisplayName("opens no session when the new password is refused")
    void refusedPassword() {
        when(confirmation.confirm(USER, "current", "123456", CLIENT)).thenReturn(Result.ok(METHODS));
        when(setPassword.execute(USER.getId(), "next")).thenReturn(Result.badRequest("weak"));

        assertThat(useCase.execute(USER.getId(), DTO, CLIENT).getError()).isEqualTo("weak");

        verifyNoInteractions(openSession, issueTokens);
    }
}
