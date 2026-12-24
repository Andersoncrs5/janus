package org.janus.modules.apikey.adapter.in.security;

import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.port.in.key.IAuthenticateApiKeyUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.CallerIdentity;
import org.janus.shared.infrastructure.security.access.RefusedCredential;

/**
 * Turns an API key into the identity of the request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ApiKeyIdentityProvider implements IdentityProvider<ApiKeyAuthenticationRequest> {

    private final IAuthenticateApiKeyUseCase authenticateApiKey;

    @Override
    public Class<ApiKeyAuthenticationRequest> getRequestType() {
        return ApiKeyAuthenticationRequest.class;
    }

    @Override
    public Uni<SecurityIdentity> authenticate(ApiKeyAuthenticationRequest request, AuthenticationRequestContext context) {
        return context.runBlocking(() -> {
            Result<Caller> result = authenticateApiKey.execute(request.getKey(), request.getClient());
            if (result.isFailure()) {
                throw RefusedCredential.because(result);
            }
            return CallerIdentity.of(result.getData());
        });
    }
}
