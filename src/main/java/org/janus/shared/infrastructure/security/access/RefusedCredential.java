package org.janus.shared.infrastructure.security.access;

import io.quarkus.security.AuthenticationFailedException;
import org.janus.shared.domain.result.Result;

import java.util.Map;
import java.util.Optional;

/**
 * Carries why a credential did not work in the only exception with which Quarkus lets an authentication fail.
 */
public final class RefusedCredential {

    private static final String REASON = "janus.refusal";

    private RefusedCredential() {
    }

    /**
     * @param reason the failure that the client gets as the answer
     */
    public static AuthenticationFailedException because(Result<?> reason) {
        return new AuthenticationFailedException(reason.getError(), Map.of(REASON, reason));
    }

    /**
     * @return nothing when the authentication failed somewhere else
     */
    public static Optional<Result<?>> reasonOf(AuthenticationFailedException failure) {
        return Optional.ofNullable(failure.getAttribute(REASON));
    }
}
