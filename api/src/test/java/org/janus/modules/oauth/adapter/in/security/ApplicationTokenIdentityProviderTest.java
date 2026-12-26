package org.janus.modules.oauth.adapter.in.security;

import io.quarkus.security.credential.TokenCredential;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.smallrye.mutiny.Uni;
import org.janus.modules.oauth.port.in.token.IAuthenticateApplicationUseCase;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.CallerIdentity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ApplicationTokenIdentityProvider")
class ApplicationTokenIdentityProviderTest {

    private static final TokenAuthenticationRequest REQUEST =
            new TokenAuthenticationRequest(new TokenCredential("token", "bearer"));
    private static final AuthenticationRequestContext CONTEXT = supplier -> Uni.createFrom().item(supplier);

    @Mock
    IAuthenticateApplicationUseCase authenticateApplication;

    @InjectMocks
    ApplicationTokenIdentityProvider provider;

    @Test
    @DisplayName("puts the application in the identity")
    void identity() {
        Caller caller = Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();
        when(authenticateApplication.execute("token")).thenReturn(Optional.of(caller));

        SecurityIdentity identity = provider.authenticate(REQUEST, CONTEXT).await().indefinitely();

        assertThat(identity.getPrincipal().getName()).isEqualTo(caller.applicationId().toString());
        assertThat(CallerIdentity.callerOf(identity)).isSameAs(caller);
        assertThat(provider.getRequestType()).isEqualTo(TokenAuthenticationRequest.class);
    }

    @Test
    @DisplayName("lets somebody else look at a token that is of no application")
    void otherToken() {
        when(authenticateApplication.execute("token")).thenReturn(Optional.empty());

        assertThat(provider.authenticate(REQUEST, CONTEXT).await().indefinitely()).isNull();
    }
}
