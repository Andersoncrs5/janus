package org.janus.modules.oauth.application.service.login;

import org.janus.modules.oauth.AuthorizationRequestSamples;
import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.dto.token.IdTokenHint;
import org.janus.modules.oauth.application.service.token.AudiencePolicy;
import org.janus.modules.oauth.application.service.token.IdTokenHints;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AuthorizationRequestPolicy")
class AuthorizationRequestPolicyTest {

    private static final OAuthClientEntity SHOP = OAuthClientSamples.webApp()
            .scopes(Set.of("openid", "email", "orders:read"))
            .audiences(List.of("https://api.example.org"))
            .build();

    @Mock
    OAuthClientRepository clients;
    @Mock
    IdTokenHints hints;
    @Spy
    AudiencePolicy audiences = new AudiencePolicy(ConfigMappings.of(
            TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.example.org")));

    @InjectMocks
    AuthorizationRequestPolicy policy;

    private static AuthorizationRequest.AuthorizationRequestBuilder request() {
        return AuthorizationRequestSamples.of(SHOP);
    }

    @Test
    @DisplayName("knows the application that sent the user, and takes what it may ask for")
    void right() {
        when(clients.findByClientId(SHOP.getClientId())).thenReturn(Optional.of(SHOP));
        when(hints.read("token")).thenReturn(Optional.of(new IdTokenHint(SHOP.getClientId(), UUID.randomUUID(), null)));
        AuthorizationRequest request =
                request().resource("https://api.example.org").idTokenHint("token").build();

        assertThat(policy.clientOf(request).getData()).isSameAs(SHOP);
        assertThat(policy.check(SHOP, request).isSuccess()).isTrue();
    }

    static Stream<Arguments> unknown() {
        return Stream.of(
                argumentSet("the application does not say who it is", request().clientId(null)),
                argumentSet("nobody knows the application", request().clientId("somebody")),
                argumentSet("the application is turned off", request().clientId("off")),
                argumentSet("the application does not log users in", request().clientId("service")),
                argumentSet("the application does not say where to go back to", request().redirectUri(null)),
                argumentSet("the address is not registered", request().redirectUri("https://evil.example/callback")),
                argumentSet("there are two applications", request().repeated("client_id")),
                argumentSet("there are two addresses", request().repeated("redirect_uri")));
    }

    @ParameterizedTest
    @MethodSource("unknown")
    @DisplayName("does not know who sent the user when")
    void unknown(AuthorizationRequest.AuthorizationRequestBuilder request) {
        Map<String, OAuthClientEntity> registered = Map.of(
                SHOP.getClientId(), SHOP,
                "off", OAuthClientSamples.webApp().isActive(false).build(),
                "service", OAuthClientSamples.service().redirectUris(SHOP.getRedirectUris()).build());
        lenient().when(clients.findByClientId(anyString()))
                .thenAnswer(call -> Optional.ofNullable(registered.get(call.<String>getArgument(0))));

        assertThat(policy.clientOf(request.build())).returns(400, Result::getStatus);
    }

    static Stream<Arguments> wrong() {
        return Stream.of(
                argumentSet("there is no response_type", request().responseType(null), "invalid_request"),
                argumentSet("it wants the tokens in the browser", request().responseType("token"),
                        "unsupported_response_type"),
                argumentSet("something is there twice", request().repeated("scope"), "invalid_request"),
                argumentSet("the parameters are in a token", request().request("eyJ"), "request_not_supported"),
                argumentSet("the parameters are somewhere else", request().requestUri("https://app.example.com/r"),
                        "request_uri_not_supported"),
                argumentSet("there is no scope", request().scopes(Set.of()), "invalid_scope"),
                argumentSet("it may not have a scope", request().scopes(Set.of("openid", "profile")), "invalid_scope"),
                argumentSet("there is no challenge", request().codeChallenge(null), "invalid_request"),
                argumentSet("the challenge is not a hash", request().codeChallenge("abc"), "invalid_request"),
                argumentSet("the challenge would show the secret", request().codeChallengeMethod("plain"),
                        "invalid_request"),
                argumentSet("the way to hash is missing", request().codeChallengeMethod(null), "invalid_request"),
                argumentSet("nobody knows what the user should do", request().prompts(Set.of("dance")),
                        "invalid_request"),
                argumentSet("the answer would go in a way that nobody knows", request().responseMode("smoke"),
                        "invalid_request"),
                argumentSet("the age of the login is not a number", request().maxAge("-1"), "invalid_request"),
                argumentSet("the ID token is of another application", request().idTokenHint("of another"),
                        "invalid_request"),
                argumentSet("the ID token is not of Janus", request().idTokenHint("foreign"), "invalid_request"),
                argumentSet("the tokens would be for another API", request().resource("https://api.example.com"),
                        "invalid_target"));
    }

    @ParameterizedTest
    @MethodSource("wrong")
    @DisplayName("tells the application what is wrong when")
    void wrong(AuthorizationRequest.AuthorizationRequestBuilder request, String error) {
        lenient().when(hints.read("of another"))
                .thenReturn(Optional.of(new IdTokenHint("another", UUID.randomUUID(), null)));

        assertThat(policy.check(SHOP, request.build()).getCode()).isEqualTo(error);
    }

    @Test
    @DisplayName("does without a challenge only for who is registered like that")
    void withoutChallenge() {
        OAuthClientEntity old = OAuthClientSamples.webApp().requiresPkce(false).build();
        AuthorizationRequest.AuthorizationRequestBuilder request = AuthorizationRequestSamples.of(old);

        assertThat(policy.check(old, request.codeChallenge(null).codeChallengeMethod(null).build()).isSuccess())
                .isTrue();
        assertThat(policy.check(old, request.codeChallenge("abc").build()).isSuccess()).isFalse();
    }
}
