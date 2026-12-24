package org.janus.modules.authentication.adapter.in.security;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.token.IAuthenticateAccessTokenUseCase;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.CurrentUser;

/**
 * Turns an access token into the identity of the request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AccessTokenIdentityProvider implements IdentityProvider<TokenAuthenticationRequest> {

    private final IAuthenticateAccessTokenUseCase authenticateAccessToken;

    @Override
    public Class<TokenAuthenticationRequest> getRequestType() {
        return TokenAuthenticationRequest.class;
    }

    @Override
    public Uni<SecurityIdentity> authenticate(TokenAuthenticationRequest request, AuthenticationRequestContext context) {
        return context.runBlocking(() -> authenticateAccessToken.execute(request.getToken().getToken())
                .map(AccessTokenIdentityProvider::identityOf)
                .orElseThrow(AuthenticationFailedException::new));
    }

    private static SecurityIdentity identityOf(Caller caller) {
        return QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal(caller.userId().toString()))
                .addAttribute(CurrentUser.CALLER, caller)
                .build();
    }
}
