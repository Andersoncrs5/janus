package org.janus.modules.oauth.application.service.logout;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.application.dto.logout.LogoutOutcome;
import org.janus.modules.oauth.application.dto.logout.LogoutRequest;
import org.janus.modules.oauth.application.dto.token.IdTokenHint;
import org.janus.modules.oauth.application.service.token.IdTokenHints;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.only;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("LogOutUseCase")
class LogOutUseCaseTest {

    private static final String BYE = "https://app.example.com/bye";
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final SessionEntity SESSION =
            SessionEntity.builder().id(UUID.randomUUID()).userId(USER.getId()).build();
    private static final OpenedSession OPENED = new OpenedSession(SESSION, USER);
    private static final OAuthClientEntity SHOP =
            OAuthClientSamples.webApp().clientId("shop").postLogoutRedirectUris(Set.of(BYE)).build();
    private static final IdTokenHint HINT = new IdTokenHint("shop", USER.getId(), SESSION.getId());
    private static final IdTokenHint ANOTHER_LOGIN =
            new IdTokenHint("shop", UUID.randomUUID(), UUID.randomUUID());

    @Mock
    IdTokenHints hints;
    @Mock
    OAuthClientRepository clients;
    @Mock
    IManageSessionsUseCase sessions;

    @InjectMocks
    LogOutUseCase useCase;

    @BeforeEach
    void setUp() {
        lenient().when(clients.findByClientId("shop")).thenReturn(Optional.of(SHOP));
        lenient().when(hints.read("token")).thenReturn(Optional.of(HINT));
        lenient().when(hints.read("another login")).thenReturn(Optional.of(ANOTHER_LOGIN));
    }

    private static LogoutRequest.LogoutRequestBuilder request() {
        return LogoutRequest.builder().idTokenHint("token").redirectUri(BYE).state("a b");
    }

    static Stream<Arguments> addresses() {
        return Stream.of(
                argumentSet("the application, with what it sent", request(), BYE + "?state=a%20b"),
                argumentSet("the application, which sent nothing", request().state(null), BYE),
                argumentSet("the page of Janus that says it", request().redirectUri(null), null));
    }

    @ParameterizedTest
    @MethodSource("addresses")
    @DisplayName("ends the login that the application shows, and then the user goes to")
    void logsOut(LogoutRequest.LogoutRequestBuilder request, String goesTo) {
        assertThat(useCase.execute(request.build(), OPENED)).isEqualTo(new LogoutOutcome.LoggedOut(goesTo));

        verify(sessions).end(USER.getId(), SESSION.getId());
    }

    @Test
    @DisplayName("ends the login that the application shows also when this browser has none")
    void withoutLogin() {
        assertThat(useCase.execute(request().state(null).build(), null)).isEqualTo(new LogoutOutcome.LoggedOut(BYE));

        verify(sessions).end(USER.getId(), SESSION.getId());
    }

    @Test
    @DisplayName("has nothing to end or to ask when nobody is logged in, and the application shows nothing")
    void nothingToEnd() {
        LogoutRequest request = LogoutRequest.builder().clientId("shop").redirectUri(BYE).build();

        assertThat(useCase.execute(request, null)).isEqualTo(new LogoutOutcome.LoggedOut(BYE));

        verifyNoInteractions(sessions);
    }

    static Stream<Arguments> doubts() {
        return Stream.of(
                argumentSet("nobody says which login it is",
                        LogoutRequest.builder(), null, null),
                argumentSet("only the name of the application says it",
                        LogoutRequest.builder().clientId("shop").redirectUri(BYE), SHOP, BYE),
                argumentSet("the application means another login",
                        request().idTokenHint("another login"), SHOP, BYE + "?state=a%20b"));
    }

    @ParameterizedTest
    @MethodSource("doubts")
    @DisplayName("lets the user decide when")
    void asks(LogoutRequest.LogoutRequestBuilder request, OAuthClientEntity client, String goesTo) {
        assertThat(useCase.execute(request.build(), OPENED))
                .isEqualTo(new LogoutOutcome.ConfirmationNeeded(USER, client, goesTo, null));

        verifyNoInteractions(sessions);
    }

    static Stream<Arguments> mistakes() {
        return Stream.of(
                argumentSet("a token of somebody else", request().idTokenHint("foreign"),
                        "id_token_hint is not an ID token of Janus"),
                argumentSet("the token of another application", request().clientId("another"),
                        "client_id is not the application that got id_token_hint"),
                argumentSet("an application that nobody knows",
                        request().idTokenHint(null).clientId("unknown"),
                        "client_id is not an application that Janus knows"),
                argumentSet("an application that was turned off",
                        request().idTokenHint(null).clientId("inactive"),
                        "client_id is not an application that Janus knows"),
                argumentSet("no application", request().idTokenHint(null),
                        "post_logout_redirect_uri needs id_token_hint or client_id"),
                argumentSet("an address that nobody registered", request().redirectUri(BYE + "/"),
                        "post_logout_redirect_uri is not registered for the application"),
                argumentSet("something twice", request().repeated("state"), "state is there more than once"));
    }

    @ParameterizedTest
    @MethodSource("mistakes")
    @DisplayName("lets the user log out, but does not take them back, after a request with")
    void wrongRequest(LogoutRequest.LogoutRequestBuilder builder, String problem) {
        lenient().when(clients.findByClientId("inactive")).thenReturn(Optional.of(
                OAuthClientSamples.webApp().isActive(false).postLogoutRedirectUris(Set.of(BYE)).build()));
        LogoutRequest request = builder.build();

        assertThat(useCase.execute(request, OPENED))
                .isEqualTo(new LogoutOutcome.ConfirmationNeeded(USER, null, null, problem));
        assertThat(useCase.execute(request, null)).isEqualTo(new LogoutOutcome.LoggedOut(null));
        verifyNoInteractions(sessions);

        assertThat(useCase.confirm(request, OPENED)).isEqualTo(new LogoutOutcome.LoggedOut(null));
        verify(sessions, only()).end(USER.getId(), SESSION.getId());
    }

    @Test
    @DisplayName("ends the login of the browser, and the one that the application shows, after the user says so")
    void confirms() {
        LogoutRequest request = request().idTokenHint("another login").build();

        assertThat(useCase.confirm(request, OPENED)).isEqualTo(new LogoutOutcome.LoggedOut(BYE + "?state=a%20b"));

        verify(sessions).end(ANOTHER_LOGIN.userId(), ANOTHER_LOGIN.sessionId());
        verify(sessions).end(USER.getId(), SESSION.getId());
    }

    @Test
    @DisplayName("does not look for a login that Janus forgot")
    void forgottenLogin() {
        when(hints.read("old")).thenReturn(Optional.of(new IdTokenHint("shop", USER.getId(), null)));
        LogoutRequest request = request().idTokenHint("old").state(null).build();

        assertThat(useCase.execute(request, null)).isEqualTo(new LogoutOutcome.LoggedOut(BYE));
        assertThat(useCase.execute(request, OPENED)).isInstanceOf(LogoutOutcome.ConfirmationNeeded.class);

        verifyNoInteractions(sessions);
    }
}
