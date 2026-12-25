package org.janus.modules.oauth.application.service.login;

import jakarta.enterprise.event.Event;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.AuthorizationRequestSamples;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome.Step;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.dto.login.ShownConsent;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.event.ApplicationAllowed;
import org.janus.modules.oauth.domain.event.ApplicationOpened;
import org.janus.modules.oauth.domain.login.AuthorizationCode;
import org.janus.modules.oauth.domain.login.CodeChallenge;
import org.janus.modules.oauth.domain.login.ResponseMode;
import org.janus.modules.oauth.port.out.AuthorizationCodeRepository;
import org.janus.modules.oauth.port.out.ConsentRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AuthorizeUseCase")
class AuthorizeUseCaseTest {

    private static final String ISSUER = "https://id.example.org";
    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp().id(UUID.randomUUID()).build();
    private static final UserEntity ANA = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final OpenedSession SESSION = new OpenedSession(SessionEntity.builder()
            .id(UUID.randomUUID())
            .userId(ANA.getId())
            .authentication(new Authentication(
                    TestClock.START.atOffset(ZoneOffset.UTC), Set.of(AuthenticationMethod.PASSWORD)))
            .build(), ANA);

    @Mock
    AuthorizationRequestPolicy policy;
    @Mock
    LoginStepPolicy loginSteps;
    @Mock
    AuthorizationCodeRepository codes;
    @Mock
    ConsentRepository consents;
    @Mock
    IResolveSessionAccessUseCase resolveAccess;
    @Mock
    IFindActivePermissionsUseCase findPermissions;
    @Mock
    Event<DomainEvent> events;
    @Spy
    TokenProperties properties =
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", ISSUER));
    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    AuthorizeUseCase useCase;

    @Captor
    ArgumentCaptor<String> hash;
    @Captor
    ArgumentCaptor<AuthorizationCode> code;

    private static AuthorizationRequest.AuthorizationRequestBuilder request(String... prompts) {
        return AuthorizationRequestSamples.of(SHOP).scopes(Set.of("openid", "orders:read")).prompts(Set.of(prompts));
    }

    private void registered(OAuthClientEntity client) {
        when(policy.clientOf(any())).thenReturn(Result.ok(client));
        doReturn(Result.ok(true)).when(policy).check(eq(client), any());
        lenient().when(loginSteps.check(any(), any())).thenReturn(Result.ok(Optional.empty()));
    }

    private void allowed(String... permissions) {
        List<Grant> grants = Stream.of(permissions)
                .map(slug -> new Grant("support", slug, PermissionEffectEnum.ALLOW, null)).toList();
        when(resolveAccess.execute(ANA.getId(), SESSION.session().getAuthentication()))
                .thenReturn(new SessionAccess(new UserAccess(Set.of("support"), grants), false));
    }

    private static Map<String, String> parametersOf(AuthorizationOutcome outcome) {
        return assertThat(outcome).asInstanceOf(type(AuthorizationOutcome.Answered.class))
                .returns("https://app.example.com/callback", AuthorizationOutcome.Answered::redirectUri)
                .actual().parameters();
    }

    @Nested
    @DisplayName("answers")
    class Answer {

        @Test
        @DisplayName("gives a code to an application that the user let have all of it")
        void givesCode() {
            registered(SHOP);
            allowed("orders:read", "users:read");
            when(consents.scopesOf(ANA.getId(), SHOP.getId())).thenReturn(Set.of("openid", "email", "orders:read"));

            AuthorizationOutcome outcome = useCase.execute(request().resource("https://api.example.org").build(), SESSION);

            InOrder order = inOrder(codes, events);
            order.verify(codes).insert(hash.capture(), code.capture());
            Set<String> scopes = Set.of("openid", "orders:read");
            order.verify(events).fire(new ApplicationOpened(
                    ANA.getId(), SHOP.getClientId(), SESSION.session().getId(), scopes));
            assertThat(code.getValue()).usingRecursiveComparison().ignoringFields("id").isEqualTo(
                    AuthorizationCode.builder()
                            .clientId(SHOP.getId())
                            .sessionId(SESSION.session().getId())
                            .redirectUri("https://app.example.com/callback")
                            .scopes(scopes)
                            .resource("https://api.example.org")
                            .nonce("n-0S6")
                            .challenge(new CodeChallenge(AuthorizationRequestSamples.CHALLENGE))
                            .expiresAt(clock.now().plusMinutes(1))
                            .build());
            assertThat(parametersOf(outcome))
                    .containsOnlyKeys("code", "state", "iss")
                    .containsEntry("state", "abc")
                    .containsEntry("iss", ISSUER)
                    .extractingByKey("code", as(STRING)).hasSize(43)
                    .satisfies(text -> assertThat(SecretTokens.hash(text)).isEqualTo(hash.getValue()));
        }

        @ParameterizedTest
        @CsvSource({", QUERY", "form_post, FORM_POST", "smoke, QUERY"})
        @DisplayName("answers in the way that the application wants, even when something is wrong")
        void responseMode(String text, ResponseMode mode) {
            when(policy.clientOf(any())).thenReturn(Result.ok(SHOP));
            doReturn(OAuthError.INVALID_REQUEST.because("Wrong")).when(policy).check(eq(SHOP), any());

            assertThat(useCase.execute(request().responseMode(text).build(), null))
                    .asInstanceOf(type(AuthorizationOutcome.Answered.class))
                    .returns(mode, AuthorizationOutcome.Answered::mode);
        }

        @Test
        @DisplayName("keeps no challenge when the application sent none")
        void withoutChallenge() {
            OAuthClientEntity old = OAuthClientSamples.webApp().isTrusted(true).build();
            registered(old);

            useCase.execute(request().scopes(Set.of("openid")).codeChallenge(null).build(), SESSION);

            verify(codes).insert(anyString(), code.capture());
            assertThat(code.getValue().challenge()).isNull();
        }
    }

    @Nested
    @DisplayName("refuses")
    class Refusal {

        @Test
        @DisplayName("sends nobody away without knowing the application")
        void stops() {
            when(policy.clientOf(any())).thenReturn(Result.badRequest("Nobody knows it"));

            assertThat(useCase.execute(request().build(), SESSION))
                    .isEqualTo(new AuthorizationOutcome.Stopped("Nobody knows it"));

            verifyNoInteractions(codes, consents, events);
        }

        @Test
        @DisplayName("tells the application what is wrong with the request, whoever is logged in")
        void refuses() {
            when(policy.clientOf(any())).thenReturn(Result.ok(SHOP));
            doReturn(OAuthError.INVALID_SCOPE.because("Not for you")).when(policy).check(eq(SHOP), any());

            assertThat(parametersOf(useCase.execute(request().build(), null))).containsExactlyInAnyOrderEntriesOf(Map.of(
                    "error", "invalid_scope", "error_description", "Not for you", "state", "abc", "iss", ISSUER));
            verifyNoInteractions(codes, consents, events);
        }

        @Test
        @DisplayName("refuses who may do nothing of what the application asks for")
        void nothingToGive() {
            registered(SHOP);
            allowed("users:read");

            assertThat(parametersOf(useCase.execute(request().scopes(Set.of("orders:read")).build(), SESSION)))
                    .containsEntry("error", "access_denied");
            verifyNoInteractions(codes, consents, events);
        }

        @Test
        @DisplayName("tells the application that the user did not allow it")
        void denies() {
            registered(SHOP);

            assertThat(parametersOf(useCase.deny(request().build())))
                    .containsEntry("error", "access_denied")
                    .containsEntry("state", "abc")
                    .containsEntry("iss", ISSUER);
        }
    }

    @Nested
    @DisplayName("looks at the login")
    class Login {

        @Test
        @DisplayName("needs the user before anything else when their login is not enough")
        void needsUser() {
            registered(SHOP);
            AuthorizationOutcome.UserNeeded needed = new AuthorizationOutcome.UserNeeded(Step.LOG_IN, "mark");
            AuthorizationRequest request = request().build();
            when(loginSteps.check(request, null)).thenReturn(Result.ok(Optional.of(needed)));

            assertThat(useCase.execute(request, null)).isSameAs(needed);

            verifyNoInteractions(codes, consents, events);
        }

        @Test
        @DisplayName("tells the application why the login of the user is not enough")
        void loginRefused() {
            registered(SHOP);
            when(loginSteps.check(any(), any())).thenReturn(OAuthError.LOGIN_REQUIRED.because("Log in first"));

            assertThat(parametersOf(useCase.execute(request("none").build(), null)))
                    .containsEntry("error", "login_required")
                    .containsEntry("error_description", "Log in first");
            verifyNoInteractions(codes, consents, events);
        }

        @Test
        @DisplayName("does not ask what the user allows when the application says so, and tells it that")
        void silent() {
            registered(SHOP);

            assertThat(parametersOf(useCase.execute(request("none").scopes(Set.of("openid")).build(), SESSION)))
                    .containsEntry("error", "consent_required");
            verifyNoInteractions(codes, events);
        }

        @Test
        @DisplayName("asks again when somebody else logged in while the question was open")
        void anotherUser() {
            registered(SHOP);

            AuthorizationOutcome outcome = useCase.allow(request().scopes(Set.of("openid")).build(), SESSION,
                    new ShownConsent(UUID.randomUUID(), Set.of("openid")));

            assertThat(outcome).isInstanceOf(AuthorizationOutcome.ConsentNeeded.class);
            verify(consents, never()).add(any(), any(), any());
            verifyNoInteractions(codes, events);
        }
    }

    @Nested
    @DisplayName("looks at what the user allows")
    class Consent {

        @Test
        @DisplayName("asks again about an application that wants it, but only once")
        void consentAgain() {
            OAuthClientEntity ours = OAuthClientSamples.webApp().isTrusted(true).build();
            registered(ours);
            AuthorizationRequest request = request("consent").scopes(Set.of("openid")).build();

            assertThat(useCase.execute(request, SESSION)).isInstanceOf(AuthorizationOutcome.ConsentNeeded.class);
            assertThat(parametersOf(useCase.allow(request, SESSION, new ShownConsent(ANA.getId(), Set.of("openid")))))
                    .containsKey("code");
        }

        @Test
        @DisplayName("asks the user, once, whether the application may have what they can give")
        void needsConsent() {
            registered(SHOP);
            allowed("orders:read");
            when(consents.scopesOf(ANA.getId(), SHOP.getId())).thenReturn(Set.of("openid"));
            PermissionEntity permission = PermissionEntity.builder().slug("orders:read").build();
            when(findPermissions.find(Set.of("orders:read"))).thenReturn(List.of(permission));

            AuthorizationOutcome outcome = useCase.execute(
                    request().scopes(Set.of("openid", "email", "orders:read", "orders:delete")).build(), SESSION);

            assertThat(outcome).isEqualTo(new AuthorizationOutcome.ConsentNeeded(
                    SHOP, ANA, "https://app.example.com/callback",
                    Set.of("openid", "email", "orders:read"), List.of(permission)));
            verifyNoInteractions(codes, events);
        }

        @Test
        @DisplayName("does not ask about an application of the house")
        void trusted() {
            OAuthClientEntity ours = OAuthClientSamples.webApp().isTrusted(true).build();
            registered(ours);

            assertThat(parametersOf(useCase.execute(request().scopes(Set.of("openid")).build(), SESSION)))
                    .containsKey("code");

            verifyNoInteractions(consents);
        }

        @Test
        @DisplayName("records what the user allows, and goes on")
        void allows() {
            registered(SHOP);
            allowed("orders:read");
            when(consents.scopesOf(ANA.getId(), SHOP.getId())).thenReturn(Set.of("openid", "orders:read"));

            AuthorizationOutcome outcome = useCase.allow(request().build(), SESSION,
                    new ShownConsent(ANA.getId(), Set.of("openid", "orders:read", "something-else")));

            assertThat(parametersOf(outcome)).containsKey("code");
            InOrder order = inOrder(consents, codes, events);
            order.verify(consents).add(ANA.getId(), SHOP.getId(), Set.of("openid", "orders:read"));
            order.verify(events).fire(new ApplicationAllowed(
                    ANA.getId(), SHOP.getClientId(), Set.of("openid", "orders:read")));
            order.verify(consents).scopesOf(ANA.getId(), SHOP.getId());
            order.verify(codes).insert(anyString(), any());
            order.verify(events).fire(any(ApplicationOpened.class));
        }
    }
}
