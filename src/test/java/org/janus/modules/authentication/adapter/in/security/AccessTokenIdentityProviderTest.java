package org.janus.modules.authentication.adapter.in.security;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.credential.TokenCredential;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.smallrye.mutiny.Uni;
import org.janus.modules.authentication.port.in.token.IAuthenticateAccessTokenUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.CallerIdentity;
import org.janus.shared.infrastructure.security.access.RefusedCredential;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccessTokenIdentityProvider")
class AccessTokenIdentityProviderTest {

    private static final TokenAuthenticationRequest REQUEST =
            new TokenAuthenticationRequest(new TokenCredential("token", "bearer"));
    private static final AuthenticationRequestContext CONTEXT = supplier -> Uni.createFrom().item(supplier);

    @Mock
    IAuthenticateAccessTokenUseCase authenticateAccessToken;

    @InjectMocks
    AccessTokenIdentityProvider provider;

    @Test
    @DisplayName("puts who the token is of in the identity")
    void identity() {
        Caller caller = Caller.builder().userId(UUID.randomUUID()).permissions(Set.of("users:read")).build();
        when(authenticateAccessToken.execute("token")).thenReturn(Optional.of(caller));

        SecurityIdentity identity = provider.authenticate(REQUEST, CONTEXT).await().indefinitely();

        assertThat(identity.isAnonymous()).isFalse();
        assertThat(identity.getPrincipal().getName()).isEqualTo(caller.userId().toString());
        assertThat(CallerIdentity.callerOf(identity)).isSameAs(caller);
        assertThat(provider.getRequestType()).isEqualTo(TokenAuthenticationRequest.class);
    }

    @Test
    @DisplayName("fails the authentication when the token is not valid")
    void invalidToken() {
        when(authenticateAccessToken.execute("token")).thenReturn(Optional.empty());

        Uni<SecurityIdentity> result = provider.authenticate(REQUEST, CONTEXT);

        assertThatThrownBy(() -> result.await().indefinitely()).isInstanceOfSatisfying(
                AuthenticationFailedException.class,
                e -> assertThat(RefusedCredential.reasonOf(e)).get().returns("invalid_token", Result::getCode));
    }
}
