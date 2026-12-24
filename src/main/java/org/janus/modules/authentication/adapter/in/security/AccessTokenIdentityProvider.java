package org.janus.modules.authentication.adapter.in.security;

import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.token.IAuthenticateAccessTokenUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CallerIdentity;
import org.janus.shared.infrastructure.security.access.RefusedCredential;
import org.janus.shared.infrastructure.web.Problem;

/**
 * Turns an access token into the identity of the request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AccessTokenIdentityProvider implements IdentityProvider<TokenAuthenticationRequest> {

    private static final Result<?> INVALID_TOKEN =
            Result.unauthorized("The access token is invalid or has expired").withCode(Problem.INVALID_TOKEN);

    private final IAuthenticateAccessTokenUseCase authenticateAccessToken;

    @Override
    public Class<TokenAuthenticationRequest> getRequestType() {
        return TokenAuthenticationRequest.class;
    }

    @Override
    public Uni<SecurityIdentity> authenticate(TokenAuthenticationRequest request, AuthenticationRequestContext context) {
        return context.runBlocking(() -> authenticateAccessToken.execute(request.getToken().getToken())
                .map(CallerIdentity::of)
                .orElseThrow(() -> RefusedCredential.because(INVALID_TOKEN)));
    }
}
