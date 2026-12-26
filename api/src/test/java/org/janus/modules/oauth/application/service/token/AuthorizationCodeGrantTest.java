package org.janus.modules.oauth.application.service.token;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.AuthorizationRequestSamples;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.RelyingParty;
import org.janus.modules.oauth.UserGrantSamples;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.ActiveGrant;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.AuthorizationCode;
import org.janus.modules.oauth.domain.login.CodeChallenge;
import org.janus.modules.oauth.domain.login.UsedCode;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.AuthorizationCodeRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.OAuthProperties;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AuthorizationCodeGrant")
class AuthorizationCodeGrantTest {

    private static final String API = "https://api.example.org";
    private static final OffsetDateTime NOW = TestClock.START.atOffset(ZoneOffset.UTC);
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp()
            .id(UUID.randomUUID())
            .audiences(List.of(API, "https://stock.example.org"))
            .build();
    private static final AuthenticatedClient CLIENT = new AuthenticatedClient(SHOP, null);
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final SessionEntity SESSION = SessionEntity.builder()
            .id(UUID.randomUUID())
            .userId(ANA.getId())
            .authentication(new Authentication(NOW.minusHours(1), Set.of(AuthenticationMethod.PASSWORD)))
            .expiresAt(NOW.plusDays(20))
            .build();
    private static final ActiveGrant ACTIVE =
            new ActiveGrant(UserGrantSamples.grant().build(), SHOP, ANA, UserAccess.NONE);
    private static final OAuthTokens TOKENS = OAuthTokens.builder().accessToken("token").build();

    @Mock
    AuthorizationCodeRepository codes;
    @Mock
    ActiveGrants grants;
    @Mock
    IResumeSessionUseCase sessions;
    @Mock
    UserTokenIssuer tokens;
    @Spy
    AudiencePolicy audiences = new AudiencePolicy(ConfigMappings.of(
            TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.example.org")));
    @Spy
    OAuthProperties properties = ConfigMappings.of(OAuthProperties.class, Map.of());
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    AuthorizationCodeGrant grant;

    @Captor
    ArgumentCaptor<UserGrant> stored;

    private static AuthorizationCode.AuthorizationCodeBuilder code() {
        return AuthorizationCode.builder()
                .id(UUID.randomUUID())
                .clientId(SHOP.getId())
                .sessionId(SESSION.getId())
                .redirectUri("https://app.example.com/callback")
                .scopes(Set.of("openid", "orders:read"))
                .nonce("n-0S6")
                .challenge(new CodeChallenge(AuthorizationRequestSamples.CHALLENGE))
                .expiresAt(NOW.plusMinutes(1));
    }

    private static TokenRequest.TokenRequestBuilder request() {
        return TokenRequest.builder()
                .grantType("authorization_code")
                .code("secret")
                .redirectUri("https://app.example.com/callback")
                .codeVerifier(RelyingParty.VERIFIER);
    }

    private void loggedIn() {
        when(sessions.find(SESSION.getId())).thenReturn(Optional.of(new OpenedSession(SESSION, ANA)));
        when(grants.open(any(), any(), any())).thenReturn(ACTIVE);
    }

    private void used(AuthorizationCode code, int uses) {
        when(codes.use(SecretTokens.hash("secret"))).thenReturn(Optional.of(new UsedCode(code, uses)));
    }

    @Test
    @DisplayName("changes the code for tokens, and remembers the login that they come from")
    void gives() {
        AuthorizationCode code = code().build();
        used(code, 1);
        loggedIn();
        when(tokens.issue(any(), any(), any(), any())).thenReturn(TOKENS);

        assertThat(grant.give(CLIENT, request().build()).getData()).isSameAs(TOKENS);

        InOrder order = inOrder(codes, grants, tokens);
        order.verify(codes).use(SecretTokens.hash("secret"));
        order.verify(grants).open(stored.capture(), eq(SHOP), eq(ANA));
        order.verify(tokens).issue(ACTIVE, API, Set.of("openid", "orders:read"), "n-0S6");
        assertThat(stored.getValue()).isEqualTo(UserGrant.builder()
                .id(code.id())
                .clientId(SHOP.getId())
                .userId(ANA.getId())
                .sessionId(SESSION.getId())
                .scopes(Set.of("openid", "orders:read"))
                .authentication(SESSION.getAuthentication())
                .lastUsedAt(NOW)
                .expiresAt(NOW.plusDays(20))
                .build());
        verifyNoMoreInteractions(grants);
    }

    @Test
    @DisplayName("lets an application go on for longer than the session, when the user let it")
    void offline() {
        used(code().scopes(Set.of("openid", "offline_access")).build(), 1);
        loggedIn();
        when(tokens.issue(any(), any(), any(), any())).thenReturn(TOKENS);

        grant.give(CLIENT, request().build());

        verify(grants).open(stored.capture(), any(), any());
        assertThat(stored.getValue())
                .returns(SESSION.getId(), UserGrant::sessionId)
                .returns(NOW.plusDays(180), UserGrant::expiresAt);
    }

    static Stream<Arguments> right() {
        return Stream.of(
                argumentSet("the application says the API at the login",
                        code().resource("https://stock.example.org"), request(), "https://stock.example.org"),
                argumentSet("the application says the API now",
                        code(), request().resource("https://stock.example.org"), "https://stock.example.org"),
                argumentSet("the application says the API twice",
                        code().resource(API), request().resource(API), API),
                argumentSet("the application follows OAuth 2.1, where the challenge makes up for the address",
                        code(), request().redirectUri(null), API),
                argumentSet("the application is too old for a challenge",
                        code().challenge(null), request().codeVerifier(null), API));
    }

    @ParameterizedTest
    @MethodSource("right")
    @DisplayName("takes the code when")
    void right(AuthorizationCode.AuthorizationCodeBuilder code, TokenRequest.TokenRequestBuilder request, String api) {
        used(code.build(), 1);
        loggedIn();
        when(tokens.issue(any(), eq(api), any(), any())).thenReturn(TOKENS);

        assertThat(grant.give(CLIENT, request.build()).getData()).isSameAs(TOKENS);
    }

    static Stream<Arguments> wrong() {
        return Stream.of(
                argumentSet("it is of another application", code().clientId(UUID.randomUUID()), request(),
                        "invalid_grant"),
                argumentSet("it is too old", code().expiresAt(NOW), request(), "invalid_grant"),
                argumentSet("the address is another", code(), request().redirectUri("https://app.example.com/"),
                        "invalid_grant"),
                argumentSet("there is neither an address nor a challenge",
                        code().challenge(null), request().redirectUri(null).codeVerifier(null), "invalid_grant"),
                argumentSet("the verifier is wrong", code(), request().codeVerifier("a".repeat(43)), "invalid_grant"),
                argumentSet("the verifier is missing", code(), request().codeVerifier(null), "invalid_grant"),
                argumentSet("somebody took the challenge out on the way", code().challenge(null), request(),
                        "invalid_grant"),
                argumentSet("the user logged out", code().sessionId(UUID.randomUUID()), request(), "invalid_grant"),
                argumentSet("the API is not the one of the login",
                        code().resource(API), request().resource("https://stock.example.org"), "invalid_target"),
                argumentSet("the application may not use the API",
                        code(), request().resource("https://bank.example.org"), "invalid_target"));
    }

    @ParameterizedTest
    @MethodSource("wrong")
    @DisplayName("gives nothing for a code when")
    void wrong(AuthorizationCode.AuthorizationCodeBuilder code, TokenRequest.TokenRequestBuilder request,
               String error) {
        used(code.build(), 1);
        lenient().when(sessions.find(SESSION.getId())).thenReturn(Optional.of(new OpenedSession(SESSION, ANA)));

        assertThat(grant.give(CLIENT, request.build())).returns(error, Result::getCode).returns(400, Result::getStatus);

        verifyNoInteractions(grants, tokens);
    }

    @Test
    @DisplayName("needs a code that somebody got")
    void unknown() {
        when(codes.use(any())).thenReturn(Optional.empty());

        assertThat(grant.give(CLIENT, request().build()).getCode()).isEqualTo("invalid_grant");
        assertThat(grant.give(CLIENT, request().code(null).build()).getCode()).isEqualTo("invalid_request");

        verify(codes, times(1)).use(any());
        verifyNoInteractions(grants, tokens);
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    @DisplayName("ends the tokens of a code that comes back, because somebody else has it too")
    void again(int uses) {
        AuthorizationCode code = code().build();
        used(code, uses);

        assertThat(grant.give(CLIENT, request().build()).getCode()).isEqualTo("invalid_grant");

        verify(grants).endStolen(code.id());
        verifyNoMoreInteractions(grants, tokens);
    }
}
