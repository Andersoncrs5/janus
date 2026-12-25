package org.janus.modules.apikey.adapter.in.security;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;
import org.janus.modules.apikey.port.in.key.IAuthenticateApiKeyUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.CallerIdentity;
import org.janus.shared.infrastructure.security.access.RefusedCredential;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ApiKeyIdentityProvider")
class ApiKeyIdentityProviderTest {

    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.9", null);
    private static final ApiKeyAuthenticationRequest REQUEST = new ApiKeyAuthenticationRequest("janus_abc", CLIENT);
    private static final AuthenticationRequestContext CONTEXT = supplier -> Uni.createFrom().item(supplier);

    @Mock
    IAuthenticateApiKeyUseCase authenticateApiKey;
    @InjectMocks
    ApiKeyIdentityProvider provider;

    @Test
    @DisplayName("puts who the key acts for in the identity")
    void identity() {
        Caller caller = Caller.builder().type(Caller.Type.API_KEY).userId(UUID.randomUUID()).build();
        when(authenticateApiKey.execute("janus_abc", CLIENT)).thenReturn(Result.ok(caller));

        SecurityIdentity identity = provider.authenticate(REQUEST, CONTEXT).await().indefinitely();

        assertThat(CallerIdentity.callerOf(identity)).isSameAs(caller);
        assertThat(provider.getRequestType()).isEqualTo(ApiKeyAuthenticationRequest.class);
    }

    @Test
    @DisplayName("fails the authentication when the key does not work")
    void invalidKey() {
        Result<Caller> refused = Result.<Caller>unauthorized("no").withCode("invalid_api_key");
        when(authenticateApiKey.execute("janus_abc", CLIENT)).thenReturn(refused);

        Uni<SecurityIdentity> result = provider.authenticate(REQUEST, CONTEXT);

        assertThatThrownBy(() -> result.await().indefinitely()).isInstanceOfSatisfying(
                AuthenticationFailedException.class,
                e -> assertThat(RefusedCredential.reasonOf(e)).containsSame(refused));
    }

    @Test
    @DisplayName("keeps the key out of the logs")
    void hidesKey() {
        assertThat(REQUEST.toString()).doesNotContain("janus_abc");
    }
}
