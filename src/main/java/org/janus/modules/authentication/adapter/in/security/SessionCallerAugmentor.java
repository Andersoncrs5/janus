package org.janus.modules.authentication.adapter.in.security;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.CurrentUser;

import java.util.UUID;

/**
 * Completes the identity of an access token with what the user may do right now, whatever the token says.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SessionCallerAugmentor implements SecurityIdentityAugmentor {

    private final IResolveUserAccessUseCase resolveUserAccess;

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (!(identity.getPrincipal() instanceof JsonWebToken token)) {
            return Uni.createFrom().item(identity);
        }
        return context.runBlocking(() -> QuarkusSecurityIdentity.builder(identity)
                .addAttribute(CurrentUser.CALLER, callerOf(token))
                .build());
    }

    private Caller callerOf(JsonWebToken token) {
        UUID userId = userIdOf(token);
        return new Caller(Caller.Type.SESSION, userId, resolveUserAccess.execute(userId).permissions());
    }

    private static UUID userIdOf(JsonWebToken token) {
        try {
            return UUID.fromString(token.getSubject());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AuthenticationFailedException("The subject of the token is not a user", e);
        }
    }
}
