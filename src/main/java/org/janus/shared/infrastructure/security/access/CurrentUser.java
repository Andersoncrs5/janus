package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.UnauthorizedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * Tells who makes the current request.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CurrentUser {

    /**
     * Attribute of the security identity, and then of the request, that holds the {@link Caller}.
     */
    public static final String CALLER = "janus.caller";

    private final SecurityIdentity identity;

    /**
     * @throws UnauthorizedException when nobody is authenticated
     */
    public Caller caller() {
        Caller caller = identity.getAttribute(CALLER);
        if (caller == null) {
            throw new UnauthorizedException();
        }
        return caller;
    }

    public UUID id() {
        return caller().userId();
    }
}
