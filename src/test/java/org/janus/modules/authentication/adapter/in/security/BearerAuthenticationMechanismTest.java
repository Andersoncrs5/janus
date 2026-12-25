package org.janus.modules.authentication.adapter.in.security;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.quarkus.vertx.http.runtime.security.ChallengeData;
import io.quarkus.vertx.http.runtime.security.HttpSecurityUtils;
import io.smallrye.mutiny.Uni;
import io.vertx.ext.web.RoutingContext;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RefusedCredential;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("BearerAuthenticationMechanism")
class BearerAuthenticationMechanismTest {

    private final BearerAuthenticationMechanism mechanism = new BearerAuthenticationMechanism();

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    RoutingContext context;

    @Mock
    IdentityProviderManager identityProviders;

    @Captor
    ArgumentCaptor<TokenAuthenticationRequest> request;

    @ParameterizedTest
    @ValueSource(strings = {"Bearer abc", "bearer abc", "BEARER  abc "})
    @DisplayName("takes the token from the header, however the scheme is written")
    void readsToken(String header) {
        SecurityIdentity identity = mock(SecurityIdentity.class);
        when(context.request().getHeader("Authorization")).thenReturn(header);
        when(identityProviders.authenticate(any())).thenReturn(Uni.createFrom().item(identity));

        assertThat(mechanism.authenticate(context, identityProviders).await().indefinitely()).isSameAs(identity);

        verify(identityProviders).authenticate(request.capture());
        assertThat(request.getValue().getToken().getToken()).isEqualTo("abc");
        assertThat(HttpSecurityUtils.getRoutingContextAttribute(request.getValue())).isSameAs(context);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "abc", "Basic dXNlcjpwYXNz", "Bearerabc"})
    @DisplayName("lets a request without a token go on as anonymous")
    void withoutToken(String header) {
        when(context.request().getHeader("Authorization")).thenReturn(header);

        assertThat(mechanism.authenticate(context, identityProviders).await().indefinitely()).isNull();
        verifyNoInteractions(identityProviders);
    }

    @Test
    @DisplayName("says that the token is what is wrong when nobody knows it")
    void unknownToken() {
        when(context.request().getHeader("Authorization")).thenReturn("Bearer abc");
        when(identityProviders.authenticate(any()))
                .thenReturn(Uni.createFrom().failure(new AuthenticationFailedException()));

        Uni<SecurityIdentity> result = mechanism.authenticate(context, identityProviders);

        assertThatThrownBy(() -> result.await().indefinitely()).isInstanceOfSatisfying(
                AuthenticationFailedException.class,
                e -> assertThat(RefusedCredential.reasonOf(e)).get().returns("invalid_token", Result::getCode));
    }

    @Test
    @DisplayName("tells how to authenticate")
    void challenge() {
        ChallengeData challenge = mechanism.getChallenge(context).await().indefinitely();

        assertThat(challenge.status).isEqualTo(401);
        assertThat(challenge.getHeaders()).hasToString("{WWW-Authenticate=Bearer realm=\"janus\"}");
        assertThat(mechanism.getCredentialTypes()).containsExactly(TokenAuthenticationRequest.class);
        assertThat(mechanism.getCredentialTransport(context).await().indefinitely().getAuthenticationScheme())
                .isEqualTo("bearer");
    }
}
