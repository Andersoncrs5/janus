package org.janus.modules.authentication.domain.session;

import java.util.UUID;

/**
 * A login that waits for the second factor.
 *
 * @param firstFactor how the user proved the first time who they are
 */
public record WaitingLogin(UUID userId, AuthenticationMethod firstFactor) {
}
