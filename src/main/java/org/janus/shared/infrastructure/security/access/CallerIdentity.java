package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.security.Caller;

/**
 * Keeps the {@link Caller} in the identity of the request, whatever they proved who they are with.
 */
public final class CallerIdentity {

    private static final String CALLER = "janus.caller";

    private CallerIdentity() {
    }

    public static SecurityIdentity of(Caller caller) {
        return QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal(caller.userId().toString()))
                .addAttribute(CALLER, caller)
                .build();
    }

    /**
     * @return {@code null} when nobody is authenticated
     */
    @Nullable
    public static Caller callerOf(SecurityIdentity identity) {
        return identity.getAttribute(CALLER);
    }
}
