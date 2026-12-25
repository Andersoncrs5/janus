package org.janus.modules.apikey.adapter.in.security;

import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.net.SocketAddress;
import io.vertx.ext.web.RoutingContext;
import jakarta.ws.rs.core.HttpHeaders;
import org.janus.modules.authentication.adapter.in.security.BearerAuthenticationMechanism;
import org.janus.shared.domain.client.ClientInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ApiKeyAuthenticationMechanism")
class ApiKeyAuthenticationMechanismTest {

    private final ApiKeyAuthenticationMechanism mechanism = new ApiKeyAuthenticationMechanism();

    @Mock
    RoutingContext context;
    @Mock
    HttpServerRequest http;
    @Mock
    IdentityProviderManager identityProviders;
    @Captor
    ArgumentCaptor<ApiKeyAuthenticationRequest> request;

    @Test
    @DisplayName("takes the key from its header, and where the request comes from")
    void readsKey() {
        SecurityIdentity identity = mock(SecurityIdentity.class);
        when(context.request()).thenReturn(http);
        when(http.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn(null);
        when(http.getHeader("X-API-Key")).thenReturn(" janus_abc ");
        when(http.getHeader(HttpHeaders.USER_AGENT)).thenReturn("payroll/1.0");
        when(http.remoteAddress()).thenReturn(SocketAddress.inetSocketAddress(4711, "203.0.113.9"));
        when(identityProviders.authenticate(any())).thenReturn(Uni.createFrom().item(identity));

        assertThat(mechanism.authenticate(context, identityProviders).await().indefinitely()).isSameAs(identity);

        verify(identityProviders).authenticate(request.capture());
        assertThat(request.getValue())
                .returns("janus_abc", ApiKeyAuthenticationRequest::getKey)
                .returns(new ClientInfo("203.0.113.9", "payroll/1.0"), ApiKeyAuthenticationRequest::getClient);
    }

    @Test
    @DisplayName("takes a key that comes as a bearer token, for the systems that send nothing else")
    void bearer() {
        when(context.request()).thenReturn(http);
        when(http.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer janus_abc");
        when(http.remoteAddress()).thenReturn(SocketAddress.inetSocketAddress(4711, "203.0.113.9"));
        when(identityProviders.authenticate(any())).thenReturn(Uni.createFrom().item(mock(SecurityIdentity.class)));

        mechanism.authenticate(context, identityProviders).await().indefinitely();

        verify(identityProviders).authenticate(request.capture());
        assertThat(request.getValue().getKey()).isEqualTo("janus_abc");
    }

    @Test
    @DisplayName("leaves every other bearer token alone, and then does not look at the header of the keys")
    void accessToken() {
        when(context.request()).thenReturn(http);
        when(http.getHeader(HttpHeaders.AUTHORIZATION)).thenReturn("Bearer eyJhbGciOiJSUzI1NiJ9.e30.c2ln");

        assertThat(mechanism.authenticate(context, identityProviders).await().indefinitely()).isNull();

        verify(http, never()).getHeader("X-API-Key");
        verifyNoInteractions(identityProviders);
    }

    @Test
    @DisplayName("lets a request without a key go on as anonymous")
    void withoutKey() {
        when(context.request()).thenReturn(http);

        assertThat(mechanism.authenticate(context, identityProviders).await().indefinitely()).isNull();

        verifyNoInteractions(identityProviders);
    }

    @Test
    @DisplayName("comes before the access token, which would take a key for a bad token, and leaves to it to tell how to authenticate")
    void beforeTheToken() {
        assertThat(mechanism.getPriority()).isGreaterThan(new BearerAuthenticationMechanism().getPriority());
        assertThat(mechanism.getChallenge(context).await().indefinitely()).isNull();
        assertThat(mechanism.getCredentialTypes()).containsExactly(ApiKeyAuthenticationRequest.class);
        assertThat(mechanism.getCredentialTransport(context).await().indefinitely().getTypeTarget())
                .isEqualTo("x-api-key");
    }
}
