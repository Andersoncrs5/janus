package org.janus.modules.oauth.adapter.in.security;

import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.token.IAuthenticateApplicationUseCase;
import org.janus.shared.infrastructure.security.access.CallerIdentity;

/**
 * Turns the access token of an application that acts for itself into the identity of the request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ApplicationTokenIdentityProvider implements IdentityProvider<TokenAuthenticationRequest> {

    private final IAuthenticateApplicationUseCase authenticateApplication;

    @Override
    public Class<TokenAuthenticationRequest> getRequestType() {
        return TokenAuthenticationRequest.class;
    }

    /**
     * @return {@code null} when the token is of no application, so others may know it
     */
    @Override
    public Uni<SecurityIdentity> authenticate(TokenAuthenticationRequest request,
                                              AuthenticationRequestContext context) {
        return context.runBlocking(() -> authenticateApplication.execute(request.getToken().getToken())
                .map(CallerIdentity::of)
                .orElse(null));
    }
}
