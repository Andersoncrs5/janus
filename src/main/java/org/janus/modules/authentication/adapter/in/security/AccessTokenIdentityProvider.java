package org.janus.modules.authentication.adapter.in.security;

import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.token.IAuthenticateAccessTokenUseCase;
import org.janus.shared.infrastructure.security.access.CallerIdentity;

/**
 * Turns the access token of a session into the identity of the request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AccessTokenIdentityProvider implements IdentityProvider<TokenAuthenticationRequest> {

    private final IAuthenticateAccessTokenUseCase authenticateAccessToken;

    @Override
    public Class<TokenAuthenticationRequest> getRequestType() {
        return TokenAuthenticationRequest.class;
    }

    /**
     * @return {@code null} when the token is of no session, so others may know it
     */
    @Override
    public Uni<SecurityIdentity> authenticate(TokenAuthenticationRequest request,
                                              AuthenticationRequestContext context) {
        return context.runBlocking(() -> authenticateAccessToken.execute(request.getToken().getToken())
                .map(CallerIdentity::of)
                .orElse(null));
    }
}
