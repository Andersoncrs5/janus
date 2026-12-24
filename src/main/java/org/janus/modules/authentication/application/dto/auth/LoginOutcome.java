package org.janus.modules.authentication.application.dto.auth;

import java.time.OffsetDateTime;

/**
 * What comes after the right password, or after the registration.
 */
public sealed interface LoginOutcome {

    /**
     * There is a session.
     */
    record Authenticated(TokenResponse tokens) implements LoginOutcome {
    }

    /**
     * There is no session until the user gives the second factor.
     *
     * @param mfaToken goes on with this login, once
     */
    record SecondFactorRequired(String mfaToken, OffsetDateTime expiresAt) implements LoginOutcome {
    }

    /**
     * There is an account, but no session until the user opens the link that went by e-mail and logs in.
     */
    record EmailNotVerified() implements LoginOutcome {
    }
}
