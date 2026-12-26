package org.janus.shared.domain.security;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * Keeps operators from acting on somebody who can do more than them, which would be a way to get more than they have.
 */
public interface OperatorLimits {

    Result<Void> checkUser(UUID userId, Caller operator);

    /**
     * For another system that looks after the user, such as the one of the staff. What the user may do because of a group
     * that the system decides about does not count, because the system can take it away in any case.
     */
    Result<Void> checkProvisioning(UUID userId, Caller operator);

    /**
     * For another system that ends the access of the user. Nobody gets more in that way, so it only cannot do it to an
     * administrator.
     */
    Result<Void> checkLockout(UUID userId, Caller operator);
}
